param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]] $MavenArgs
)

$ErrorActionPreference = 'Stop'
# Ensure Windows PowerShell 5.1 negotiates a modern TLS version with Maven Central.
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$version = '3.10.3'
$cacheRoot = Join-Path $env:USERPROFILE '.m2\wrapper\dists'
$mavenHome = Join-Path $cacheRoot "apache-maven-$version"
$mavenCommand = Join-Path $mavenHome 'bin\mvn.cmd'
$downloadUrl = "https://dlcdn.apache.org/maven/maven-3/$version/binaries/apache-maven-$version-bin.zip"
$expectedSha512 = '008350813d96c3c8acfb9aab794f4ee6604d6834a48b313201a4dbd37836b65b1a116dd1f70a6352155fd9cde0296574beb00ee74e9d3484ecd233932d298fe9'
$projectRoot = Split-Path -Parent $PSScriptRoot

function Get-JavaHomeInfo([string] $jdkHome) {
    if ([string]::IsNullOrWhiteSpace($jdkHome)) { return $null }
    $javaExe = Join-Path $jdkHome 'bin\java.exe'
    if (-not (Test-Path -LiteralPath $javaExe -PathType Leaf)) { return $null }

    # A JDK ships a plain-text "release" metadata file. Read JAVA_VERSION
    # from it rather than invoking `java -version`: Java writes that banner to
    # stderr, which newer PowerShell versions can promote to NativeCommandError
    # when ErrorActionPreference is Stop.
    $releaseFile = Join-Path $jdkHome 'release'
    if (Test-Path -LiteralPath $releaseFile -PathType Leaf) {
        $releaseText = Get-Content -LiteralPath $releaseFile -Raw
        $versionMatch = [regex]::Match($releaseText, '(?m)^JAVA_VERSION="(?<version>[^"]+)"')
        if ($versionMatch.Success) {
            $versionText = $versionMatch.Groups['version'].Value
            $majorMatch = [regex]::Match($versionText, '^(?<major>\d+)')
            if ($majorMatch.Success) {
                return [pscustomobject]@{ Home = $jdkHome; Major = [int]$majorMatch.Groups['major'].Value }
            }
        }
    }

    # Fallback for unusual JDK distributions without a release metadata file.
    # Start-Process redirects stderr to a file, avoiding PowerShell's native
    # stderr-to-error-record conversion entirely.
    $stdoutFile = [IO.Path]::GetTempFileName()
    $stderrFile = [IO.Path]::GetTempFileName()
    try {
        $process = Start-Process -FilePath $javaExe -ArgumentList '-version' -Wait -PassThru -NoNewWindow `
            -RedirectStandardOutput $stdoutFile -RedirectStandardError $stderrFile
        if ($process.ExitCode -ne 0) { return $null }
        $output = (Get-Content -LiteralPath $stdoutFile -Raw -ErrorAction SilentlyContinue) + "`n" +
                  (Get-Content -LiteralPath $stderrFile -Raw -ErrorAction SilentlyContinue)
        $versionMatch = [regex]::Match($output, 'version\s+"?(?<version>\d+)')
        if ($versionMatch.Success) {
            return [pscustomobject]@{ Home = $jdkHome; Major = [int]$versionMatch.Groups['version'].Value }
        }
    }
    catch {
        Write-Verbose "Could not inspect Java at $jdkHome`: $($_.Exception.Message)"
    }
    finally {
        Remove-Item -LiteralPath $stdoutFile, $stderrFile -Force -ErrorAction SilentlyContinue
    }
    return $null
}

# Prefer Oracle JDK 27 when installed. A valid JAVA_HOME is considered, but
# an older selection never masks a newer JDK 25+ present on this machine.
$candidates = New-Object System.Collections.Generic.List[string]
if ($env:JAVA_HOME) { $candidates.Add($env:JAVA_HOME) }
$javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
if ($javaCommand -and $javaCommand.Source) {
    try {
        $resolvedJava = (Resolve-Path -LiteralPath $javaCommand.Source).Path
        $candidates.Add((Split-Path -Parent (Split-Path -Parent $resolvedJava)))
    } catch { }
}
if ($env:ProgramFiles) {
    $javaInstallRoot = Join-Path $env:ProgramFiles 'Java'
    $preferred = Join-Path $javaInstallRoot 'jdk-27.0.1'
    if (Test-Path -LiteralPath $preferred -PathType Container) { $candidates.Add($preferred) }
    if (Test-Path -LiteralPath $javaInstallRoot -PathType Container) {
        Get-ChildItem -LiteralPath $javaInstallRoot -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending |
            ForEach-Object { $candidates.Add($_.FullName) }
    }
}

$javaHomes = @()
foreach ($candidate in ($candidates | Select-Object -Unique)) {
    $info = Get-JavaHomeInfo $candidate
    if ($info -and $info.Major -ge 25) { $javaHomes += $info }
}
if ($javaHomes.Count -eq 0) {
    throw 'A JDK 25 or later was not found. This project uses JavaFX 27. Keep Oracle OpenJDK 27.0.1 installed and set JAVA_HOME to its folder, for example C:\Program Files\Java\jdk-27.0.1.'
}
$selectedJdk = $javaHomes | Sort-Object Major -Descending | Select-Object -First 1
$env:JAVA_HOME = $selectedJdk.Home
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + [IO.Path]::PathSeparator + $env:PATH
Write-Host "Using JDK $($selectedJdk.Major) from $env:JAVA_HOME" -ForegroundColor DarkCyan

if (-not (Test-Path -LiteralPath $mavenCommand -PathType Leaf)) {
    Write-Host "Apache Maven $version is not installed. Downloading the verified Maven distribution..." -ForegroundColor Cyan
    New-Item -ItemType Directory -Force -Path $cacheRoot | Out-Null
    $zipFile = Join-Path $cacheRoot "apache-maven-$version-bin.zip"
    $temporaryHome = Join-Path $cacheRoot "apache-maven-$version-extract"
    try {
        if (Test-Path -LiteralPath $zipFile) { Remove-Item -LiteralPath $zipFile -Force }
        if (Test-Path -LiteralPath $temporaryHome) { Remove-Item -LiteralPath $temporaryHome -Recurse -Force }
        $downloaded = $false
        for ($attempt = 1; $attempt -le 3 -and -not $downloaded; $attempt++) {
            try {
                Invoke-WebRequest -Uri $downloadUrl -OutFile $zipFile -UseBasicParsing
                $actualHash = (Get-FileHash -LiteralPath $zipFile -Algorithm SHA512).Hash.ToLowerInvariant()
                if ($actualHash -ne $expectedSha512) {
                    throw "Maven archive checksum verification failed. Expected $expectedSha512 but received $actualHash."
                }
                $downloaded = $true
            } catch {
                if ($attempt -eq 3) { throw }
                Write-Warning "Maven download attempt $attempt failed: $($_.Exception.Message). Retrying..."
                Start-Sleep -Seconds 2
                if (Test-Path -LiteralPath $zipFile) { Remove-Item -LiteralPath $zipFile -Force }
            }
        }
        Expand-Archive -LiteralPath $zipFile -DestinationPath $temporaryHome -Force
        $extractedHome = Join-Path $temporaryHome "apache-maven-$version"
        if (-not (Test-Path -LiteralPath (Join-Path $extractedHome 'bin\mvn.cmd') -PathType Leaf)) {
            throw 'The verified Maven archive did not contain the expected bin\mvn.cmd file.'
        }
        if (Test-Path -LiteralPath $mavenHome) { Remove-Item -LiteralPath $mavenHome -Recurse -Force }
        Move-Item -LiteralPath $extractedHome -Destination $mavenHome
    }
    finally {
        if (Test-Path -LiteralPath $zipFile) { Remove-Item -LiteralPath $zipFile -Force }
        if (Test-Path -LiteralPath $temporaryHome) { Remove-Item -LiteralPath $temporaryHome -Recurse -Force }
    }
}

if (-not (Test-Path -LiteralPath $mavenCommand -PathType Leaf)) {
    throw "Maven bootstrap failed: expected executable not found at $mavenCommand"
}

Write-Host "Using Maven $version from $mavenHome" -ForegroundColor DarkCyan
Push-Location $projectRoot
try {
    & $mavenCommand '-f' (Join-Path $projectRoot 'pom.xml') @MavenArgs
    $mavenExitCode = $LASTEXITCODE
}
finally {
    Pop-Location
}
exit $mavenExitCode

param(
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$projectRoot = Split-Path -Parent $PSScriptRoot
$installRoot = Join-Path $env:USERPROFILE '.floodact-ghana\whisper'
$binaryDirectory = Join-Path $installRoot 'binary'
$modelDirectory = Join-Path $installRoot 'models'
$archivePath = Join-Path $installRoot 'whisper-bin-win-x64.zip'
$modelPath = Join-Path $modelDirectory 'ggml-small.en.bin'
$binaryUrl = 'https://github.com/ggml-org/whisper.cpp/releases/download/b5454/whisper-bin-x64.zip'
$binarySha256 = '6ba69e3482d7826214f90a6a9c84ca07782aec1e1d0c6a7c30c994fd5d816ccb'
$modelUrl = 'https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.en.bin?download=true'
$modelSha1 = 'db8a495a91d927739e50b3fc1cc4c6b8f6c2d022'

New-Item -ItemType Directory -Force -Path $binaryDirectory, $modelDirectory | Out-Null

Write-Host 'FloodAct Ghana - local Whisper.cpp setup' -ForegroundColor Cyan
Write-Host 'This installs a local English speech recognizer. Recognition runs on this PC; there is no speech subscription.' -ForegroundColor Gray

function Invoke-VerifiedResumableDownload {
    param(
        [Parameter(Mandatory = $true)][string]$Uri,
        [Parameter(Mandatory = $true)][string]$Destination,
        [Parameter(Mandatory = $true)][ValidateSet('SHA1', 'SHA256')][string]$Algorithm,
        [Parameter(Mandatory = $true)][string]$ExpectedHash,
        [Parameter(Mandatory = $true)][long]$MinimumBytes,
        [Parameter(Mandatory = $true)][string]$Description,
        [switch]$ForceDownload
    )

    $curl = Get-Command 'curl.exe' -ErrorAction SilentlyContinue
    if (-not $curl) {
        throw 'curl.exe was not found. On Windows 10/11 it is normally included. Install/enable the Windows curl command, then rerun this setup script.'
    }

    $partialPath = $Destination + '.part'

    # Reuse a previous complete file when it already passes the trusted checksum.
    if ($ForceDownload) {
        Remove-Item -LiteralPath $Destination, $partialPath -Force -ErrorAction SilentlyContinue
    }
    if (-not $ForceDownload -and (Test-Path -LiteralPath $Destination)) {
        $currentHash = (Get-FileHash -LiteralPath $Destination -Algorithm $Algorithm).Hash.ToLowerInvariant()
        if ($currentHash -eq $ExpectedHash.ToLowerInvariant() -and (Get-Item -LiteralPath $Destination).Length -ge $MinimumBytes) {
            Write-Host "$Description is already downloaded and verified." -ForegroundColor Green
            return
        }

        # The previous Invoke-WebRequest attempt may have left a truncated file.
        # Preserve the largest partial file so curl can continue from its byte offset.
        if (-not (Test-Path -LiteralPath $partialPath)) {
            Move-Item -LiteralPath $Destination -Destination $partialPath -Force
        } else {
            $destinationLength = (Get-Item -LiteralPath $Destination).Length
            $partialLength = (Get-Item -LiteralPath $partialPath).Length
            if ($destinationLength -gt $partialLength) {
                Remove-Item -LiteralPath $partialPath -Force
                Move-Item -LiteralPath $Destination -Destination $partialPath -Force
            } else {
                Remove-Item -LiteralPath $Destination -Force
            }
        }
    }

    if (Test-Path -LiteralPath $partialPath) {
        $partialSize = (Get-Item -LiteralPath $partialPath).Length
        Write-Host "Resuming $Description from $partialSize bytes already downloaded..." -ForegroundColor Yellow
    } else {
        Write-Host "Downloading $Description..." -ForegroundColor Yellow
    }

    # curl -C - resumes an existing .part file. Retry transient network/EOF
    # failures and leave the partial file in place if the connection drops again.
    $curlArguments = @(
        '--location', '--fail', '--show-error',
        '--retry', '12', '--retry-delay', '5',
        '--connect-timeout', '30',
        '--continue-at', '-',
        '--progress-bar',
        '--output', $partialPath,
        $Uri
    )
    $curlHelp = (& $curl.Source --help all 2>$null | Out-String)
    if ($curlHelp -match '--retry-all-errors') {
        $curlArguments = @('--retry-all-errors') + $curlArguments
    }

    & $curl.Source @curlArguments
    $curlExitCode = $LASTEXITCODE
    if ($curlExitCode -ne 0) {
        throw "$Description download stopped (curl exit code $curlExitCode). The partial download was kept at '$partialPath'. Rerun this script to resume it; do not delete the .part file."
    }

    if (-not (Test-Path -LiteralPath $partialPath)) {
        throw "$Description download did not create the expected file '$partialPath'."
    }
    $downloadedLength = (Get-Item -LiteralPath $partialPath).Length
    if ($downloadedLength -lt $MinimumBytes) {
        throw "$Description is only $downloadedLength bytes; expected at least $MinimumBytes. The partial file was kept so setup can resume."
    }

    $actualHash = (Get-FileHash -LiteralPath $partialPath -Algorithm $Algorithm).Hash.ToLowerInvariant()
    if ($actualHash -ne $ExpectedHash.ToLowerInvariant()) {
        Remove-Item -LiteralPath $partialPath -Force -ErrorAction SilentlyContinue
        throw "$Description checksum mismatch. Expected $ExpectedHash; received $actualHash. The untrusted file was removed. Rerun setup to download a fresh copy."
    }

    Move-Item -LiteralPath $partialPath -Destination $Destination -Force
    Write-Host "$Description downloaded and checksum-verified." -ForegroundColor Green
}

$existingCli = Get-ChildItem -Path $binaryDirectory -Filter 'whisper-cli.exe' -File -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
if ($Force -or -not $existingCli) {
    Invoke-VerifiedResumableDownload -Uri $binaryUrl -Destination $archivePath -Algorithm 'SHA256' -ExpectedHash $binarySha256 -MinimumBytes 1000000 -Description 'the official Windows x64 whisper.cpp package' -ForceDownload:$Force
    Get-ChildItem -Path $binaryDirectory -Force | Remove-Item -Recurse -Force
    Expand-Archive -Path $archivePath -DestinationPath $binaryDirectory -Force
}

$cli = Get-ChildItem -Path $binaryDirectory -Filter 'whisper-cli.exe' -File -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $cli) { throw "whisper-cli.exe was not found after extracting the official package into $binaryDirectory." }

if ($Force -or -not (Test-Path -LiteralPath $modelPath)) {
    Invoke-VerifiedResumableDownload -Uri $modelUrl -Destination $modelPath -Algorithm 'SHA1' -ExpectedHash $modelSha1 -MinimumBytes 400MB -Description 'the official ggml-small.en speech model (about 466 MiB)' -ForceDownload:$Force
} else {
    # Verify an existing model on every run; never trust filename/existence alone.
    $existingModelHash = (Get-FileHash -LiteralPath $modelPath -Algorithm SHA1).Hash.ToLowerInvariant()
    if ($existingModelHash -ne $modelSha1 -or (Get-Item -LiteralPath $modelPath).Length -lt 400MB) {
        Invoke-VerifiedResumableDownload -Uri $modelUrl -Destination $modelPath -Algorithm 'SHA1' -ExpectedHash $modelSha1 -MinimumBytes 400MB -Description 'the official ggml-small.en speech model (about 466 MiB)' -ForceDownload:$Force
    }
}

# Keep .env values project-local and ignored by Git. Preserve all unrelated settings.
$envFile = Join-Path $projectRoot '.env'
$lines = [System.Collections.Generic.List[string]]::new()
if (Test-Path -LiteralPath $envFile) {
    foreach ($existingLine in (Get-Content -LiteralPath $envFile)) { $lines.Add([string]$existingLine) }
}
function Set-FloodActEnvValue([System.Collections.Generic.List[string]]$items, [string]$key, [string]$value) {
    $pattern = '^\s*' + [Regex]::Escape($key) + '\s*='
    $found = -1
    for ($i = 0; $i -lt $items.Count; $i++) {
        if ($items[$i] -match $pattern) {
            if ($found -lt 0) {
                $found = $i
            } else {
                # Remove duplicate active entries so a stale later value cannot override this one.
                $items.RemoveAt($i)
                $i--
            }
        }
    }
    $entry = $key + '="' + $value.Replace('"', '\"') + '"'
    if ($found -ge 0) { $items[$found] = $entry }
    else { $items.Add($entry) }
}
Set-FloodActEnvValue $lines 'FLOODACT_WHISPER_CPP' $cli.FullName
Set-FloodActEnvValue $lines 'FLOODACT_WHISPER_MODEL' $modelPath
[System.IO.File]::WriteAllLines($envFile, $lines, [System.Text.UTF8Encoding]::new($false))

Write-Host ''
Write-Host 'Whisper.cpp installation completed and both downloads passed checksum verification.' -ForegroundColor Green
Write-Host "Executable: $($cli.FullName)"
Write-Host "Model:      $modelPath"
Write-Host "Config:     $envFile"
Write-Host ''
Write-Host 'Close and restart FloodAct. In System settings, confirm Voice input reports Whisper.cpp, then test a natural Ghanaian-English sentence.' -ForegroundColor Cyan
Write-Host 'The small.en model is English-only. Twi/English code-switching is not enabled by this setup.' -ForegroundColor Yellow

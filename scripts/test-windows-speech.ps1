$ErrorActionPreference = 'Stop'
Write-Host 'FloodAct Windows Speech diagnostic' -ForegroundColor Cyan
try {
    Add-Type -AssemblyName System.Speech
    $recognizers = [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers()
    if ($null -eq $recognizers -or $recognizers.Count -eq 0) {
        throw 'No System.Speech recognizer is installed. Windows microphone testing may work while the legacy System.Speech engine required by this build is unavailable. Install an English Speech recognition component or use a supported alternate recognizer.'
    }
    Write-Host 'Installed recognizers:'
    foreach ($recognizer in $recognizers) {
        Write-Host (" - {0} ({1})" -f $recognizer.Name, $recognizer.Culture.Name)
    }
    $selected = $recognizers | Where-Object { $_.Culture.Name -ieq 'en-GB' } | Select-Object -First 1
    if ($null -eq $selected) { $selected = $recognizers | Where-Object { $_.Culture.Name -ieq 'en-US' } | Select-Object -First 1 }
    if ($null -eq $selected) { $selected = $recognizers | Where-Object { $_.Culture.Name -like 'en-*' } | Select-Object -First 1 }
    if ($null -eq $selected) { throw 'A recognizer exists, but no English recognizer is installed. FloodAct voice commands currently require English.' }

    $engine = [System.Speech.Recognition.SpeechRecognitionEngine]::new($selected)
    try {
        $engine.SetInputToDefaultAudioDevice()
        Write-Host ("Microphone opened successfully using {0}. Speak now (15-second test)…" -f $selected.Culture.Name) -ForegroundColor Green
        $result = $engine.Recognize([TimeSpan]::FromSeconds(15))
        if ($null -eq $result) {
            Write-Warning 'The microphone opened, but no speech was transcribed within 15 seconds. Check Windows microphone privacy, input selection, mute state and input level.'
        } else {
            Write-Host ("Recognized: {0}" -f $result.Text) -ForegroundColor Green
        }
    } finally {
        $engine.Dispose()
    }
} catch {
    Write-Host ("SPEECH DIAGNOSTIC FAILED: {0}" -f $_.Exception.Message) -ForegroundColor Red
    exit 1
}

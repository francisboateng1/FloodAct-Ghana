# FloodAct Ghana Voice Assistant

## What it does

The desktop workspace includes two-way voice interaction:

- **Preferred speech input:** local `whisper.cpp` through Java Sound microphone capture. Voice activity is detected locally; completed utterances are written as temporary 16 kHz mono WAV files, transcribed by `whisper-cli`, and deleted after the transcript is read.
- **Fallback speech input:** Windows `System.Speech` when the Whisper executable/model paths have not been configured.
- **Speech output:** Windows `System.Speech` synthesis by default. Piper can be configured as a preferred offline synthesizer.
- **Command interpretation:** a deterministic local command router. It is not an LLM, does not make up live data and does not make hydrological predictions.
- **Conversation lifecycle:** the microphone stays open between turns, pauses while FloodAct speaks, flushes buffered audio when resumed, and returns to listening for the next request.

No audio is uploaded by the Whisper input path. The one-time model/CLI download requires internet; recognition itself is local. Temporary utterance audio is deleted after each transcription attempt.

The configured `small.en` model is English-only. It may transcribe Ghanaian-accented English, but accent performance varies by speaker, microphone and environment. It does not support Twi/English code-switching in this setup. Do not represent it as a Ghanaian-language model or claim perfect recognition.

## Install Whisper.cpp on Windows

From PowerShell in the folder containing `pom.xml`, run:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\setup-whisper-windows.ps1
```

The installer downloads the official Windows x64 CLI from the `ggml-org/whisper.cpp` release and the `ggml-small.en.bin` model from the `ggerganov/whisper.cpp` model repository. It checks a pinned SHA-256 digest for the Windows archive and the model SHA-1 recorded for the upstream model file before accepting them. Files are stored under `%USERPROFILE%\.floodact-ghana\whisper`; the project `.env` is updated with `FLOODACT_WHISPER_CPP` and `FLOODACT_WHISPER_MODEL`. The `.env` file is git-ignored. No Azure subscription, cloud speech account or API key is needed.

Restart FloodAct after setup. Open **System settings** and confirm that the voice status reports `Whisper.cpp · local offline English transcription`. If Whisper is not installed/configured, FloodAct explicitly reports that it is using the older Windows System.Speech fallback.

The model is approximately 466 MiB and uses more memory/CPU than the legacy Windows recognizer. On lower-resource laptops, the `base.en` model is a faster, smaller alternative; change the model path to a valid `ggml-base.en.bin` after downloading it from the official model repository. `small.en` is the initial quality-oriented choice; actual Ghanaian-English accuracy must be evaluated with the intended users.

### Microphone and sensitivity

1. Open **Windows Settings → Privacy & security → Microphone**.
2. Enable **Microphone access** and **Let desktop apps access your microphone**.
3. Set the intended recording device as the Windows default input, and ensure it is not muted.
4. Start FloodAct and wait for `Listening · Whisper.cpp`.
5. Speak a complete request, then pause. FloodAct uses an energy-based end-of-utterance detector and normally submits the audio after roughly 800 ms of silence.

The default voice-activity RMS threshold is `430`. If background noise triggers false recordings, increase `FLOODACT_WHISPER_VAD_RMS` (for example 650). If quiet speech is not detected, lower it (for example 300). Change it in the OS environment or project `.env`, then restart FloodAct. Avoid very low values in noisy rooms.

## Windows System.Speech fallback

When Whisper is not configured, FloodAct uses the installed Windows `System.Speech` recognizer and default microphone. Install an English Speech component under **Windows Settings → Time & language → Language & region → Language options → Speech** and allow microphone access for desktop apps. The selected Windows recognizer locale is shown in the voice status. This older fallback may be less accurate for Ghanaian English.

## Commands understood

Examples include:

- `open the dashboard`
- `show me the Ghana map`
- `open the incident register`
- `open the satellite catalogue`
- `open the processing lab`
- `show environmental observations`
- `open community reports`
- `show candidate safe places`
- `open alerts`
- `show risk triage`
- `open historical analysis`
- `open reports and audit`
- `open system settings`
- `how many incidents are recorded?`
- `how many field reports are saved?`
- `how many safe places are candidates?`
- `what is the system status?`
- `start guided tour`
- `next section` / `previous section`
- `guide me through the map`
- `explain this page`
- `help`

The command router uses repository queries for local counts. It labels those values as local saved records; it does not represent them as live national conditions.

## Safety limits

- A voice command cannot create, approve or transmit a public warning.
- Risk questions use the same 72-hour non-demo local-record triage as the Risk Triage screen; the response is not a hydrological forecast or official warning.
- Startup welcome is enabled by default on supported Windows systems and can be disabled in System Settings. Enabling Voice from System Settings starts the welcome-and-listen flow.
- An `AUTHORised` alert still requires the existing named-human authorisation workflow and explicit operator submission.
- Voice cannot mark a shelter safe, verify a route, confirm a flood extent or issue evacuation advice.
- Speech recognition can mishear place names, numbers and accents. Review all text and evidence in the visible interface before acting.
- Do not use this academic/local assistant as the sole channel for emergency response.

## Optional Piper output

To use a custom Piper voice, set both environment variables before launching FloodAct:

```text
FLOODACT_PIPER_EXE=C:/tools/piper/piper.exe
FLOODACT_PIPER_MODEL=C:/tools/piper/en_US-lessac-medium.onnx
```

If Piper is configured but cannot produce an audio file, FloodAct falls back to the operating-system speech synthesizer when one is available. No Piper model is bundled in this source archive.

## Troubleshooting

| Symptom | Check |
|---|---|
| Microphone button is disabled | Speech input is only enabled on Windows in this build. |
| Whisper status shows fallback | Run `scripts\setup-whisper-windows.ps1`, restart FloodAct, and confirm the two paths are present in `.env`. |
| No speech is detected | Check desktop microphone permission and the default input device. Lower `FLOODACT_WHISPER_VAD_RMS` for quiet speech; raise it for noise. |
| Speech test works but the app ignores speech | Confirm the status reports Whisper.cpp, check the displayed transcript, then test navigation with a short request such as `open the map`. If the transcript is correct but no response follows, investigate command routing rather than the microphone. |
| Transcript is inaccurate | Try a quieter room, speak in complete natural sentences and compare base.en/small.en. Accuracy varies; the English-only model does not support Twi code-switching. |
| Transcript appears but no voice reply | Enable voice in System settings and check Windows has an installed speech voice/audio output. |
| Voice output is too quiet | Adjust Playback volume in System settings and the Windows output device level. |
| Piper fails | Confirm executable path, ONNX model path and that the model matches the Piper runtime; system speech is used as fallback where supported. |

Voice processing is asynchronous. It does not block the JavaFX interface. Turning voice OFF stops microphone capture and active speech playback; visual alerts and status updates continue.


## Continuous conversation and page guidance (3.1.9 work)

When Whisper is configured, Java Sound maintains the microphone line across turns. An energy-based detector segments the utterance, Whisper transcribes it locally, then the service pauses and waits while the Java voice service plays the reply. The microphone line is flushed and listening resumes after speech output. The operator can stop the whole conversation with the top-bar control. If capture or transcription fails, the shell attempts bounded recovery with increasing delays. The Windows System.Speech worker remains available as a fallback when Whisper is not configured.

Voice navigation accepts commands such as `open the map`, `guide me through the map`, `open the Sentinel satellite catalogue`, and `explain this page`. Say `start guided tour` to begin at the dashboard, `next section` or `previous section` to move through the workspace, and `explain this page` to repeat the current section guide. The shell changes the active page and the assistant describes the currently visible module. Explanations are local, deterministic help content; this is not an LLM chatbot and cannot infer arbitrary content outside the application data model.

Target-machine testing is still required for microphone device loss, audio echo, long idle sessions, CPU latency, recognition of varied Ghanaian English accents and repeated speech turns. The current release has not been validated for Twi/English code-switching.


## Windows System.Speech fallback diagnostic (3.1.9)

The older Windows System.Speech fallback reports its actual startup error rather than displaying a false listening state. The standalone diagnostic below is only for checking that fallback; it does not test the Whisper.cpp path.

Run this independent check from the project root in PowerShell:

```powershell
 powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-windows-speech.ps1
```

The script lists installed System.Speech recognizers, opens the default microphone and attempts a 15-second transcription. This is important because Windows Settings microphone tests and the legacy .NET `System.Speech` recognition engine are different paths; a successful Windows microphone test alone does not prove that System.Speech has an installed English recognizer or can open the selected input device. Share the complete diagnostic output if it fails.

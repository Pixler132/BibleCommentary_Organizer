# Making the audio: instructions for the other machine

**Status, 2026-12-18:** the render script is written and tested on short chapters: `audio_render/`, see
[ADR-0010](../ADR/ADR-0010-Audio_Rendering.md). The graphics card works, at about 13 times faster than speech.
The full run has not started. `audio_render/setup.sh` replaces "Setting up" below: the plain
`kokoro-onnx[gpu]` install ends up on the processor.

## Decided by the owner

- All audio is made ahead of time, not while the app is used. Making it on demand was too slow.
- Voice: **Michael** (`am_michael`) from Kokoro, picked by ear from five samples.
- The app highlights the **sentence** being spoken, not the single word, and moves along with the audio.
- The highlight has a different colour in light mode and dark mode.

**Not confirmed:** the audio format. Suggested: Opus, 24 kbps, mono. The owner mentioned "34", which may
have meant 24 or 32. Settle this before the full run: quality can't be added back afterwards.

## How big the job is

34.2 million words, about 3,300 hours of audio at Michael's measured 173 words a minute.

| Format | All eight |
|---|---|
| WAV, uncompressed | about 570 GB |
| Opus 32 kbps | about 48 GB |
| Opus 24 kbps | about 36 GB |

| Commentary | Million words | Hours of audio | Days on the Steam Deck |
|---|---|---|---|
| People's New Testament | 0.39 | 38 | 0.9 |
| Jamieson-Fausset-Brown | 1.77 | 171 | 3.9 |
| Barnes | 2.70 | 260 | 6.0 |
| Adam Clarke | 3.54 | 341 | 7.9 |
| Keil & Delitzsch | 4.00 | 385 | 8.9 |
| Calvin | 6.18 | 595 | 13.8 |
| Matthew Henry | 7.29 | 702 | 16.3 |
| John Gill | 8.35 | 804 | 18.6 |
| **All eight** | **34.2** | **about 3,300** | **about 76** |

Measured on the Steam Deck, 615 words of Matthew Henry on Ruth 2: the full model runs 1.8 times faster than
speech, the compressed one (`int8`) 2.3 times, about 59 days. The processor sits at 96-100% and reached
90 C within 45 seconds. These are nonstop figures from one short test. Time the other machine with a
real chapter before predicting its total.

## What to copy over

1. This repository.
2. The database comes with it, packed. Run `python3 database/unpack_database.py`, and don't rebuild it.
3. From `~/Documents/GitHub/Test_Repos/tts_trial/models/` on the Steam Deck, or from the
   [kokoro-onnx release](https://github.com/thewh1teagle/kokoro-onnx/releases/tag/model-files-v1.0):

| File | SHA-256 |
|---|---|
| `kokoro-v1.0.onnx` (326 MB) | `7d5df8ecf7d4b1878015a32686053fd0eebe2bc377234608764cc0ef3636a6c5` |
| `voices-v1.0.bin` (28 MB) | `bca610b8308e8d99f32e6fe4197e7ec01679264efed0cac9140fe9c29f1fbf7d` |

Those two hashes are of the files tested here. The release page publishes none to compare with.

## Setting up

Use a separate Python environment, not the app's. Tested here: Python 3.13, `kokoro-onnx` 0.6.1,
`onnxruntime` 1.32.0, `soundfile` 0.14.0. `ffmpeg` is needed for Opus.

```
python3 -m venv audioenv
audioenv/bin/pip install kokoro-onnx==0.6.1 soundfile
```

With an NVIDIA card, install `"kokoro-onnx[gpu]==0.6.1"` instead. **The graphics card route is untested.**
Check that it is really used: `onnxruntime.get_available_providers()` must list `CUDAExecutionProvider`,
and the card must show load during a render. Otherwise it runs on the processor, as it did here.

## The process, in order

1. **Write the text clean-up** and listen to it on a few chapters. Changing it later means rendering again.
   - References: `Isa. liv. 1`, `John iii. 21`, `v. 4`, `ver. 4-16`, `Gen 1:20`, `cxxxvi.`
   - Abbreviations: `b. c. 1312`, `&c.`, `i. e.`, `viz.`, `lib.`, `fol.`, `MSS.`
   - Square brackets: some are words to read (`Blessed [are] the meek`), some name a source (`[CALVIN]`).
   - Greek (Clarke, Barnes, Calvin, Keil & Delitzsch) and Hebrew (Clarke, Calvin, Keil & Delitzsch). Often the
     same word follows in English letters, so decide whether to skip the original.
   - John Gill's source notes, such as `apud Euseb. Praepar. Evangel. l. 11. c. 6.`: read or skip?
2. **Write the render script.** It must:
   - render one sentence at a time, and split very long ones at `;` or `:`
   - save each chapter of each commentary as one Opus file, plus a small file of sentence timings
   - record, per sentence: start, end, which comment, and where it begins and ends in the **original**
     text. The highlight needs the text on screen, not the cleaned-up text.
   - store a fingerprint of the original text, so the app can tell if the text has changed since
   - write to a temporary name and rename when complete, so stopping never leaves a half file
   - skip finished chapters, so it can be stopped and started again
   - list failures and carry on
   - show progress, time left, and processor and graphics use
3. **Render Ruth 2, Matthew Henry.** Listen to it and check the timings against the sound.
4. **Render the People's New Testament**, the smallest. Build the player and highlight on it.
5. **Render the rest**, one commentary at a time.
6. **Bring back** the audio and timing files. They stay out of git, like the database.

Keep the first Opus files as the master copy. Compressing them again loses quality.

## Highlight colours

| Mode | Highlight | Text on it | Contrast |
|---|---|---|---|
| Light | `#ffd9b3` peach | `#1b1d21` | 12.7 : 1 |
| Dark | `#5a4500` deep amber | `#ffffff` | 9.2 : 1 |

- Contrast of light against dark decides readability, far more than hue. Both pass
  [WCAG 1.4.6](https://www.w3.org/WAI/WCAG22/Understanding/contrast-enhanced.html), which asks for 7 : 1.
- Light mode: in [Rello and Bigham 2017](https://doi.org/10.1145/3132525.3132546) (341 people), black text read fastest on peach,
  orange and yellow, and slowest on blue-grey. White was not tested. Moderate.
- Dark mode: that study says nothing about light text on dark. The amber is a design choice. Low.
- Neither colour differs much in brightness from the page (1.3 and 1.9 to 1), so underline the sentence too.

## Licenses

- **Kokoro's model and voices:** Apache 2.0, from its [model card](https://huggingface.co/hexgrad/Kokoro-82M). The card says it was trained only on
  "permissive/non-copyrighted" audio, including CC BY recordings and speech from other companies' systems. That is the maker's own statement. Moderate.
- **kokoro-onnx:** MIT. It uses espeak-ng, which is GPL, to work out pronunciation. Both are used only to
  make the audio and are not part of the app.
- ADR-0006 (public domain or MIT only) was written for commentary texts. The owner chose Michael with
  "Apache license" shown beside it. Whether that rule should cover voices was not answered.

## Other voices tested

| Voice | Times faster than speech | License |
|---|---|---|
| Piper, Norman | 11.9 | public domain |
| Piper, John | 11.1 | public domain |
| Piper, LJSpeech | 3.8 | public domain |
| Piper, Cori (high) | 2.1 | public domain |

The Piper licenses are from each voice's own card; the Piper program is GPL. Supertonic was not timed:
its model has a custom license with limits on use. The samples are in `Test_Repos/tts_trial/samples/`.

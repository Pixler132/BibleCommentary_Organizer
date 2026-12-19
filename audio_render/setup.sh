#!/usr/bin/env bash
# Get ready to render audio, once per machine: the voice engine, its model and the database.
# Everything lands in audio/, which git ignores. Safe to run again: it skips what is there.
set -euo pipefail
cd "$(dirname "$0")/.."
python3 -c "import wx" || { echo "Install the window toolkit first: sudo apt install python3-wxgtk4.0"; exit 1; }
command -v ffmpeg >/dev/null || { echo "Install ffmpeg first: sudo apt install ffmpeg"; exit 1; }

mkdir -p audio/models
[ -f database/commentaries.db ] || python3 database/unpack_database.py

# onnxruntime 1.27 and later need CUDA 13, so this stays on 1.26, which uses CUDA 12.
[ -d audio/env ] || python3 -m venv audio/env
if ! audio/env/bin/python -c "import kokoro_onnx, onnxruntime as o; assert 'CUDAExecutionProvider' in o.get_available_providers()" 2>/dev/null; then
  audio/env/bin/pip install "kokoro-onnx==0.6.1" "onnxruntime-gpu[cuda,cudnn]==1.26.*"
  # kokoro-onnx also brings the processor-only onnxruntime, which overwrites the graphics card one.
  audio/env/bin/pip uninstall -y onnxruntime
  audio/env/bin/pip install --force-reinstall --no-deps "onnxruntime-gpu==1.26.*"
fi

cd audio/models
from=https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0
for file in kokoro-v1.0.onnx voices-v1.0.bin; do
  [ -f "$file" ] || { curl -fL -o "$file.part" "$from/$file" && mv "$file.part" "$file"; }
done
sha256sum -c <<'SUMS'
7d5df8ecf7d4b1878015a32686053fd0eebe2bc377234608764cc0ef3636a6c5  kokoro-v1.0.onnx
bca610b8308e8d99f32e6fe4197e7ec01679264efed0cac9140fe9c29f1fbf7d  voices-v1.0.bin
SUMS
echo "Ready. Start with: python3 audio_render/window.py"

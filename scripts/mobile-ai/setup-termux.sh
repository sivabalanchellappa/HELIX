#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

pkg update -y
pkg upgrade -y
pkg install -y git cmake clang make libandroid-spawn curl wget nodejs-lts cloudflared tmux termux-api

mkdir -p "$HOME/src" "$HOME/models" "$HOME/logs" "$HOME/.config/hitler-ai"
if [ ! -d "$HOME/src/llama.cpp/.git" ]; then
  git clone https://github.com/ggml-org/llama.cpp.git "$HOME/src/llama.cpp"
else
  git -C "$HOME/src/llama.cpp" pull --ff-only
fi

cmake -S "$HOME/src/llama.cpp" -B "$HOME/src/llama.cpp/build" \
  -DCMAKE_BUILD_TYPE=Release \
  -DGGML_OPENMP=OFF \
  -DGGML_LLAMAFILE=OFF
cmake --build "$HOME/src/llama.cpp/build" --target llama-server -j 2

MODEL="$HOME/models/Qwen3.5-4B-Q4_K_M.gguf"
if [ ! -s "$MODEL" ]; then
  echo "Downloading the Qwen3.5 4B Q4_K_M model (~3 GB)..."
  curl -fL --retry 5 --retry-delay 3 -C - \
    "https://huggingface.co/ggml-org/Qwen3.5-4B-GGUF/resolve/main/Qwen3.5-4B-Q4_K_M.gguf" \
    -o "$MODEL"
fi

echo
echo "Setup complete. Model: $MODEL"
echo "Next: run scripts/mobile-ai/start-model.sh"

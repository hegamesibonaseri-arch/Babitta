#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/Babitta
PKG="app/src/main/java/com/babitta/music"

# Compute freeGb and usedFraction directly via StatFs in MediaLibraryScreen.kt
# so it never depends on LibraryUiState having freeStorageBytes/totalStorageBytes
python3 - << 'PYEOF'
path = "app/src/main/java/com/babitta/music/feature/library/MediaLibraryScreen.kt"
with open(path, "r") as f:
    src = f.read()

old_block = """    val freeGb = uiState.freeStorageBytes / (1024.0 * 1024.0 * 1024.0)
    val totalGb = uiState.totalStorageBytes.coerceAtLeast(1L) / (1024.0 * 1024.0 * 1024.0)
    val usedFraction = ((totalGb - freeGb) / totalGb).toFloat().coerceIn(0f, 1f)"""

new_block = """    val (freeGb, usedFraction) = remember(uiState.isScanning) {
        try {
            val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
            val freeBytes = stat.availableBytes.toDouble()
            val totalBytes = stat.totalBytes.coerceAtLeast(1L).toDouble()
            val freeG = freeBytes / (1024.0 * 1024.0 * 1024.0)
            val usedFrac = ((totalBytes - freeBytes) / totalBytes).toFloat().coerceIn(0f, 1f)
            freeG to usedFrac
        } catch (_: Exception) {
            0.0 to 0f
        }
    }"""

if old_block in src:
    src = src.replace(old_block, new_block)
    with open(path, "w") as f:
        f.write(src)
    print("Replaced storage calculation in MediaLibraryScreen.kt")
else:
    print("Block not found; inspecting lines 65-90:")
    lines = src.splitlines()
    for i in range(max(0, 64), min(len(lines), 90)):
        print(f"{i+1}: {lines[i]}")
PYEOF

git add .
git commit -m "Compute storage via StatFs directly in MediaLibraryScreen"
git push origin main

echo "✅ Pushed StatFs fix for MediaLibraryScreen.kt!"

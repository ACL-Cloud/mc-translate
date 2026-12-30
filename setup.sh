#!/usr/bin/env bash
# Build the trusted kit separately from all customer inputs.
set -euo pipefail
umask 077
home=$(realpath -m "${MC_TRANSLATE_HOME:-$HOME/.cache/mc-translate}")
cd "$(dirname "$(realpath "$0")")"
export CARGO_TARGET_DIR=${CARGO_TARGET_DIR:-$home/target}
export JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=4 -XX:-UseJVMCICompiler -XX:+UseSerialGC -Xmx3g"
[[ $(uname -sm) == 'Linux x86_64' ]] || { echo 'Requires Linux x86_64' >&2; exit 1; }
mkdir -p "$home/downloads"
exec 9>"$home/lock"
flock 9
python3 -I -c 'import tomllib' || { echo 'Requires Python 3.11 or newer' >&2; exit 1; }
missing=0
for tool in curl python3 gcc make patch cargo tar sha256sum taskset flock bwrap; do
    command -v "$tool" >/dev/null || { echo "Missing $tool (bwrap comes from bubblewrap)" >&2; missing=1; }
done
if ! printf '#include <zlib.h>\nint main(void){return !zlibVersion();}\n' | gcc -x c - -lz -o /dev/null 2>/dev/null; then
    echo 'Missing zlib development files (zlib1g-dev)' >&2
    missing=1
fi
if ! systemctl --user show -p Version >/dev/null 2>&1; then
    for tool in prlimit timeout; do
        command -v "$tool" >/dev/null || { echo "Missing $tool" >&2; missing=1; }
    done
    echo 'Using per-process limits without user systemd'
elif ! command -v systemd-run >/dev/null; then
    echo 'Missing systemd-run' >&2
    missing=1
fi
if [[ $missing != 0 && ${1:-} != --prepare-only ]]; then exit 1; fi
# Hash relative paths too. The same source tree can move between builds.
id=$(find setup.sh translate.sh Cargo.{toml,lock} crates/plugin-translate shim adapters tools -type f ! -path '*/__pycache__/*' -print0 | LC_ALL=C sort -z | xargs -0 sha256sum | sha256sum | cut -d' ' -f1)
kit=$home/kit
if [[ -f $kit/id && $(cat "$kit/id") == "$id" && -x $kit/plugin-translate ]]; then
    echo "Kit current: $id"
    exit "$missing"
fi
stage=$(mktemp -d "$home/setup.XXXXXXXX")
trap 'rm -rf "$stage"' EXIT
mkdir "$stage"/{libs,meta,captured,mock,jdk}
while read -r sha url; do
    f=$home/downloads/${url##*/}
    if [[ ! -f $f ]] || ! echo "$sha  $f" | sha256sum --status -c -; then
        curl --proto '=https' --proto-redir '=https' -fsSL --retry 3 "$url" -o "$f.part"
        echo "$sha  $f.part" | sha256sum -c -
        mv "$f.part" "$f"
    fi
    case "$f" in
        */cb66132) tar xzf "$f" --strip-components=1 -C "$stage/mock" ;;
        *.tar.gz) tar xzf "$f" --strip-components=1 -C "$stage/jdk" ;;
        */lombok-*) lombok=$f ;;
        *.jar) cp "$f" "$stage/libs/" ;;
    esac
done < tools/portable.lock
python3 -B -I tools/libraries/setup.py "$stage" "$home/downloads"
rm -f "$stage/Relocate.class"
mkdir -p "$stage/mock/gen"
cp tools/BuildParameters.java "$stage/mock/gen/"
unset FAST PATCHED JAVAC_OPTS
# The shim build uses a javac argument file with relative source names.
repo=$PWD
(
    cd "$stage"
    # The VM checkout had an extra pattern() stub. Drop only its deletion
    # from the first hunk when patching the pinned upstream tree.
    sed -e '0,/@@ -32,235 /s//@@ -32,234 /' -e '/^-.*pattern(java.util.regex.Pattern p, @org.jspecify.annotations.Nullable Component c)/d' "$repo/shim/base.patch" | patch -s -p1 -d mock
    # This API build predates the interface declaration of pattern().
    sed -i "/pattern(java.util.regex.Pattern p, Component c)/s/@Override //" mock/src/main/java/io/papermc/paper/command/brigadier/argument/VanillaArgumentProviderMock.java
    PATCHED=1 bash "$repo/shim/build.sh" "$repo/shim" mock libs "$lombok" api jdk
    mv api/classes shim
    jdk/bin/javac -nowarn -proc:none -cp 'shim:libs/*' -d prep "$repo"/tools/prep/*.java
    echo '{}' > base.json
    python3 -I "$repo/tools/meta.py" base.json shim meta/reachability-metadata.json libs/paper-api-*.jar
    python3 -I "$repo/tools/clean_libs.py" libs clean
    rm -rf libs mock api base.json
    mv clean libs
)
cp tools/native-image-jvm "$stage/"
cp -r adapters "$stage/"
cargo build --locked --release -j 2 -p plugin-translate --features portable
cp "$CARGO_TARGET_DIR/release/plugin-translate" "$stage/"
echo "$id" > "$stage/id"
if [[ -d $kit ]]; then mv "$kit" "$stage.old"; fi
if ! mv "$stage" "$kit"; then
    if [[ -d $stage.old ]]; then mv "$stage.old" "$kit"; fi
    exit 1
fi
rm -rf "$stage.old"
echo "Prepared $id"
exit "$missing"

# Lumen runs this as root with $1 = an emulator's package: copies the app's APK files aside, uninstalls it
# completely, then installs it again from the copies (split APKs too). The copies stay until it's back.
# CI runs the same file on the test device.
P="$1"
D=/data/local/tmp/lumen-reinstall/"$P"; rm -rf $D; mkdir -p $D
for a in $(pm path "$P" | sed 's/^package://'); do cp "$a" $D/; done
ls $D/*.apk >/dev/null 2>&1 || exit 2
pm uninstall "$P" >/dev/null 2>&1
T=0; for f in $D/*.apk; do T=$((T + $(stat -c %s "$f"))); done
S=$(pm install-create -r -S $T | grep -oE '[0-9]+' | head -1)
i=0; for f in $D/*.apk; do pm install-write -S $(stat -c %s "$f") $S $i "$f" >/dev/null; i=$((i + 1)); done
if pm install-commit $S >/dev/null 2>&1 || pm install -r $D/base.apk >/dev/null 2>&1; then rm -rf $D; exit 0; fi
exit 1

# Lumen runs this as root before starting an emulator, with $1 = its package name. CI runs the same file.
# Old-style emulators (RetroArch targets Android 9) read games with the classic storage permission, which
# Android 11+ treats as "restricted": it must be allow-listed and granted, plus legacy storage allowed.
P="$1"
for perm in READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE; do
  pm grant "$P" android.permission.$perm 2>/dev/null
  cmd appops set "$P" $perm allow 2>/dev/null
done
cmd appops set "$P" LEGACY_STORAGE allow 2>/dev/null
cmd appops set "$P" MANAGE_EXTERNAL_STORAGE allow 2>/dev/null
# Restricted permissions also need their "restriction exempt" flags, or Android keeps them denied.
for perm in READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE; do
  pm set-permission-flags "$P" android.permission.$perm restriction-installer-exempt 2>/dev/null ||
    cmd package set-permission-flags "$P" android.permission.$perm restriction-installer-exempt 2>/dev/null
  pm grant "$P" android.permission.$perm 2>/dev/null
done
# RetroArch cores copied in with root must carry RetroArch's own owner and SELinux label (the label of its
# data folder, with its private categories), or RetroArch isn't allowed to load them and dies at launch.
for D in /data/data/"$P"/cores /data/user/0/"$P"/cores; do
  [ -d "$D" ] || continue
  u=$(stat -c %u /data/data/"$P"); c=$(stat -c %C /data/data/"$P")
  chown -R "$u:$u" "$D"; chmod 755 "$D"; chmod 644 "$D"/* 2>/dev/null
  [ -n "$c" ] && chcon -R "$c" "$D" 2>/dev/null
done
# RetroArch caches its list of cores (info/core_info.cache) and doesn't notice cores added from outside, so
# they're missing from Load Core until the cache is rebuilt. Drop the cache when any core is newer than it.
for I in /data/data/"$P"/info /data/user/0/"$P"/info; do
  C="$I/core_info.cache"
  [ -f "$C" ] || continue
  if [ -n "$(find /data/data/"$P"/cores -newer "$C" -name '*.so' 2>/dev/null | head -1)" ]; then rm -f "$C"; fi
done
# A process keeps the storage view it started with: stop it so the next start sees the files.
am force-stop "$P"
true

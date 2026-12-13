# The root service behind the stand-in su (started as root by the CI script).
Q=/data/local/tmp/lumen-su/q
while true; do
  for f in "$Q"/*.cmd; do
    [ -f "$f" ] || continue
    b="${f%.cmd}"; mv "$f" "$b.run" || continue
    ( sh "$b.run" > "$b.out" 2>&1; echo $? > "$b.rc.tmp"; chmod 666 "$b.out" "$b.rc.tmp"; mv "$b.rc.tmp" "$b.rc"; rm -f "$b.run" ) &
  done
  sleep 0.05
done

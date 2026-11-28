#!/usr/bin/env bash
# Light load test for the traceability endpoint. Simulates the "auditor-preca" consumer:
# N requests launched at a fixed interval WITHOUT waiting for the previous one (no client timeout in
# the incident; here --max-time is only a safety net), plus one small "probe" request per cycle (also
# asynchronous, so the cadence never depends on how slow the service is) that measures what other users
# of the service feel meanwhile. A request that fails or times out is recorded as "000" (not 2xx).
#
# usage: perf/run.sh <label> <heavy-path> [requests=78] [interval_seconds=30] [base_url=http://localhost:8080]
set -u
LABEL="$1"
HEAVY_PATH="$2"
N="${3:-78}"
INTERVAL="${4:-30}"
BASE="${5:-http://localhost:8080}"
PROBE_PATH="/contenedores/TGHU4471201/trazabilidad"   # the "36 rows" container of the incident log
OUT="$(dirname "$0")/results"
mkdir -p "$OUT"
HEAVY="$OUT/$LABEL-heavy.txt"
PROBE="$OUT/$LABEL-probe.txt"
: > "$HEAVY"; : > "$PROBE"
FMT='%{http_code} %{time_total} %{size_download}\n'

for i in $(seq 1 "$N"); do
  curl -s -o /dev/null --max-time 120 -w "$FMT" "$BASE$HEAVY_PATH" >> "$HEAVY" 2>/dev/null &
  curl -s -o /dev/null --max-time 20 -w "$FMT" "$BASE$PROBE_PATH" >> "$PROBE" 2>/dev/null &
  sleep "$INTERVAL"
done
wait

summary() {
  # prints: count, ok(2xx), failed, p50, p95, max (seconds), avg size (KB)
  sort -k2 -n "$1" | awk -v name="$2" '
    { t[NR]=$2; s+=$3; if ($1 ~ /^2/) ok++; else bad++ }
    END {
      if (NR==0) { print name ": no data"; exit }
      p50=t[int((NR+1)*0.50)]; p95=t[int(NR*0.95)>0?int(NR*0.95):1]; mx=t[NR]
      printf "%-8s n=%d ok=%d failed=%d p50=%.3fs p95=%.3fs max=%.3fs avg_size=%.1fKB\n", name, NR, ok, bad, p50, p95, mx, s/NR/1024
    }'
}
echo "== $LABEL ($N requests every ${INTERVAL}s) =="
summary "$HEAVY" "heavy"
summary "$PROBE" "probe"

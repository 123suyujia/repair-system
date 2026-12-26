#!/usr/bin/env bash
# 依次跑全部接口冒烟。用法: scripts/run_all_smoke.sh [baseUrl]
# 注意：这些脚本会写入测试数据，跑完请重新执行 db/seed.sql 恢复演示数据。
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
BASE="${1:-http://localhost:8080/repair-system}"
for s in smoke_auth.py smoke_tickets.py smoke_state_machine.py smoke_dashboard.py smoke_photos.py smoke_security.py smoke_export_audit.py smoke_dorm_audit.py smoke_asset.py smoke_appointment.py smoke_maintenance.py smoke_student_photos.py; do
  echo "==== $s"
  python3 "$DIR/$s" "$BASE" | tail -1
done
echo "ALL SMOKE PASSED"

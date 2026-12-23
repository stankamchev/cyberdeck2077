#!/usr/bin/env bash
set -euo pipefail

REPO_DIR="${1:-/home/stambeto/Work/cyberdeck2077}"
cd "$REPO_DIR"

# 1. Create workspace and capture root pane (cyber-pm)
ws=$(herdr workspace create --cwd "$REPO_DIR" --label cyberdeck-widgets --no-focus)
pm_pane=$(printf '%s\n' "$ws" | jq -r '.result.root_pane.pane_id')

# 2. Split 2-column, 5-pane layout:
#    Left:  cyber-pm (top), raw adb/build.sh runner (bottom)
#    Right: cyber-designer (top), cyber-engineer (mid), cyber-qa (bottom)
des_pane=$(herdr pane split "$pm_pane" --direction right --no-focus | jq -r '.result.pane.pane_id')
adb_pane=$(herdr pane split "$pm_pane" --direction down --no-focus | jq -r '.result.pane.pane_id')
eng_pane=$(herdr pane split "$des_pane" --direction down --no-focus | jq -r '.result.pane.pane_id')
qa_pane=$(herdr pane split "$eng_pane" --direction down --no-focus | jq -r '.result.pane.pane_id')

# 3. Launch Antigravity CLI (agy) with Gemini 4 Neon and custom studio personas
herdr agent start cyber-pm       --kind agy --pane "$pm_pane"  --timeout 60000 -- --agent cyber-pm       --model gemini-4-neon --effort medium
herdr agent start cyber-designer --kind agy --pane "$des_pane" --timeout 60000 -- --agent cyber-designer --model gemini-4-neon --effort high
herdr agent start cyber-engineer --kind agy --pane "$eng_pane" --timeout 60000 -- --agent cyber-engineer --model gemini-4-neon --effort high
herdr agent start cyber-qa       --kind agy --pane "$qa_pane"  --timeout 60000 -- --agent cyber-qa       --model gemini-4-neon --effort high

# 4. Initialize raw ADB / build.sh runner pane
herdr pane run "$adb_pane" "adb devices && ls -lh Cyberdeck-2077.apk"

cat <<EOF
CyberDeck Widgets Studio workspace ready!
  pm_pane:  $pm_pane (cyber-pm)
  des_pane: $des_pane (cyber-designer)
  eng_pane: $eng_pane (cyber-engineer)
  qa_pane:  $qa_pane (cyber-qa)
  adb_pane: $adb_pane (raw adb/build.sh)
EOF

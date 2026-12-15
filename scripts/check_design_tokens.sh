#!/usr/bin/env bash
# Run from the repository root. A match indicates a UI literal or legacy styling to review.
set -eu
pattern='[0-9]+(\.dp|\.sp)\b|Color\(0x|tween\([0-9]|Outlined(Button|Card|TextField)|uppercase\(|D-DIN|d_din|performHapticFeedback|\.vibrate\(|HapticFeedbackConstants|VibrationEffect'
paths=(app/src/main/kotlin/com/niranjan/ninety/ui app/src/debug/kotlin app/src/main/kotlin/com/niranjan/ninety/MainActivity.kt)
echo "rg -n '$pattern' ${paths[*]} -g '!Tokens.kt' -g '!Haptics.kt'"
result=0
rg -n "$pattern" "${paths[@]}" -g '!Tokens.kt' -g '!Haptics.kt' || result=$?
case $result in
  1) echo 'No matching UI literals, legacy references or direct haptic APIs.' ;;
  0) exit 1 ;;
  *) exit "$result" ;;
esac

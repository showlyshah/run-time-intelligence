# Liquid Glass theme removal archive

- Date: 2026-12-05
- Reason: User requested removal after repeated app crashes when selecting Liquid Glass.
- Archived file: `MainActivity.before-removal.kt` is the complete source immediately before this removal.
- Restoration: copy the archived source back to `expense-tracker/app/src/main/java/com/sha/mymoney/MainActivity.kt` if the theme needs to be recovered.
- Scope of current change: remove Liquid Glass from the selectable theme list and redirect any saved Liquid Glass selection to Neumorphism. Other styles and app logic remain unchanged.

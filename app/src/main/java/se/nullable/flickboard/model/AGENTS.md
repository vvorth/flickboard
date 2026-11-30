# model/

Pure data model of keys and layouts, plus small persistence (`AppDatabase.kt`, Room).

- `KeyM.kt` (large, grep it): `Layout(mainLayer, locale, shiftLayer = autoShift, controlLayer, symbolLayer, miniSymbolLayer, textDirection…)` → `Layer(keyRows)` → `KeyM(actions: Map<Direction, Action>, …)`.
  `Action` is a sealed class covering `Text`, cursor jumps, delete, modifiers, layer toggles and so on, and each
  action has its own visual. `Direction`: a 3×3 grid, `TOP_LEFT` … `CENTER` … `BOTTOM_RIGHT`.
- `layouts/`: one file per layout (`<LANG><Style>.kt`, e.g. `ENMessagEase.kt`, `RUMessagEase.kt`, `ENThumbKey.kt`).
  Shared pieces live in `CommonMessagEase.kt` (control keys, shared symbols) and `NumMessagEase.kt` / `NumMini.kt` (numeric layers).
  Each file ends with a `@Preview`.
- `emoji/` (DB generated at build time by build-logic), `clipboard/`, `zalgo/`, `credits/`.

## Adding a layout

1. Copy `layouts/ENMessagEase.kt` (or the closest relative) and reuse the `CommonMessagEase` pieces.
2. Register it: `LetterLayerOption` (or `NumericLayerOption`) in `ui/settings/enums.kt`, adding a `letterLayerOption_*` string in `values/strings.xml`.
3. `model/layouts/SymbolLayerTest.kt` (in `app/src/test`) checks the symbol layers, so run the unit tests.

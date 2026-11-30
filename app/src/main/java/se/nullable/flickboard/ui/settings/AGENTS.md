# ui/settings/

- `Setting.kt`: the framework. `Setting<T>` is backed by SharedPreferences (`SettingsContext`), and `SettingMeta`
  defines the kinds (`Bool`, enum, float, text, …) and their editors.
- `AppSettings.kt` (~1000 lines): every setting as a `val x = SettingMeta.<Kind>(key = "x", label = R.string.setting_x, description = R.string.setting_x_desc, …)`,
  and near the bottom the lists that place each setting on a page. Grep for a neighbouring setting instead of reading the whole file.
- `enums.kt`: option enums (`LetterLayerOption`, `NumericLayerOption`, `Handedness`, …), each with a string label.
- `pages.kt`, `items.kt`: settings screens and row widgets. `MockedSharedPreferences.kt`: backs `SettingsContext.mock` (in-memory overrides for previews).

## Adding a setting

1. Add `val` in `AppSettings.kt` next to related ones, and add it to the right page list in the same file.
2. Add `setting_<key>` and `setting_<key>_desc` to `app/src/main/res/values/strings.xml`.
3. To read it, copy how a neighbouring setting is consumed (e.g. `rg 'autoCapitalize' app/src/main/java`).
   Never rename a `key`, because stored user preferences depend on it.

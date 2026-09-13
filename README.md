# Food Fez

Android recipe organiser that builds a local library from pictures of recipe pages.

## Features (v0.1)

- Add recipes from a picture (photo picker / file browse) or paste from the clipboard
- Copies each picture into a local `FoodFez` folder (prefers `Documents/FoodFez`, otherwise app Documents)
- Saves metadata beside the image as JSON: name, reference, full text, tags
- OCR via ML Kit; parser suggests name, page reference, ingredient tags, and time in 30-minute blocks
- Filter list by common tags (Chicken, Beef, Salmon, Rice, Potato, Pasta — editable)
- Help screen that cycles through replaceable slides
- Placeholder fez icon you can replace

## Sample picture

A sample cookbook page lives in `foods/20260912_192550.jpg` for manual testing on a device/emulator.

## Open in Android Studio

1. Open this folder as an existing project
2. Let Gradle sync (SDK path is in `local.properties`)
3. Run on a phone or emulator (API 26+)

## Replaceables

| What | Where |
|------|--------|
| App icon | `app/src/main/res/drawable/ic_launcher_foreground.xml` and `mipmap-*` |
| Help slides | `app/src/main/res/drawable/help_slide_1.xml` … `_3.xml` (swap for PNG/JPG drawables) |

## Storage layout

```
FoodFez/
  recipes/<id>.jpg
  recipes/<id>.json
  config/common_tags.json
```

Example metadata:

```json
{
  "id": "...",
  "name": "Cajun Style Prawns & Spicy Rice",
  "reference": "Air Fryer Cookbook page 109",
  "fullText": "...",
  "tags": ["Rice", "60 mins"],
  "imageFileName": "....jpg"
}
```

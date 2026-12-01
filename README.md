# Food Fez

Android recipe organiser that builds a local library from pictures of recipe pages.

## Features

Build a local recipe library from photos (gallery, files, camera, or clipboard)
OCR extracts recipe title, page number, cooking time, and tags
Add a single recipe or add pages under a new/existing source (e.g. a cookbook)
Optional food picture for list thumbnails
Recipe details view with parsed ingredients and full OCR text
Pinch-zoom recipe page image (zoom kept when switching to details)
Filter by source, cooking method, max time, favourites, search, and tag groups
List filters are remembered when you open a recipe and return
Favourites (heart) with optional “favourites to top”
Shopping list: mark recipes with a trolley, collate ingredients, tick items, copy, and clear
Food tags matched from the ingredients list only (e.g. “chicken stock” is not tagged as chicken)
Cooking methods including oven, air fryer, grill, slow cooker, pressure cooker, and more
Manage sources and tags; rescan all recipes with a progress bar
Backup and restore under Documents/FoodFez
Options for title display style and picture rotation
In-app camera confirm with rotate / retry / OK

## Open in Android Studio

1. Open this folder as an existing project
2. Let Gradle sync (SDK path is in `local.properties`)
3. Run on a phone or emulator (API 26+)

## Download

Ready made build is available here:
https://drive.google.com/file/d/1D3nOndLwijJJM9RL92vLthHuu_eOar83/view?usp=drive_link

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

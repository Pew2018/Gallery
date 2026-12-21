# Gallery

Gallery is an Android app for the photos and videos on your device. Browsing, organizing, and editing stay on the phone.

## Start

On first launch, allow access to photos and videos. That shows items in the system library. Folders marked `.nomedia` stay hidden until you allow access to all files. On Android 11 and later, open **Settings → Security → App permissions** and turn on all-files access. You can change this later in the same place.

Pull down on a library screen to scan again.

## Find your photos

The bottom bar can show Albums, All, Favorites, and Photos. Search stays on the right. In **Settings → Browsing** you choose which of those four appear, and in what order.

- **Albums** lists folders. Open one to see its files. Long-press an album to pin it, move it, hide it, exclude it, or delete it.
- **All** shows every photo and video the app can see.
- **Favorites** holds photos and albums you have marked.
- **Photos** holds collections you build from albums or from favorites. Deleting a collection removes only the collection, not the files.

Inside an album, All, Favorites, or a collection, the search icon in the top bar filters file names on that screen. The search button on the bottom bar opens search across albums, paths, and file names, with scope, type, album, date, and favorites filters, sorting, and recent searches.

The grid remembers its sort, grouping (off, by day, month, or year), layout, column count, and name filter per folder. The three-dot menu in the top bar holds filter, grouping, and view. Hidden folders and excluded folders are managed from the album long-press menu and from **Settings → Security**.

Long-press a photo to select it, then drag to select more. From the selection you can share, copy, move, rename, hide, or delete.

## View

Tap a photo or video to open it full screen, then swipe between items.

- Pinch or double-tap to zoom, when those gestures are on.
- Swipe down to close, when that gesture is on.
- **Details** shows the file name, path, size, dates, and camera information when the file has them.
- Videos play in the app, with speed, mute, loop, and frame-by-frame export. You can also open a video in the system player. Pinch to zoom and pan while zoomed; tap to show or hide the bars.
- The viewer hides the keyboard and follows your screen-orientation, brightness, and background choices. Album lists keep the theme either way.

## Edit a photo

Open **Edit** on a photo to crop, rotate, flip, resize, or draw. The brush can paint a color, a mosaic, or a blur. Undo is available.

Save a copy in the same folder, pick another place, or replace the original. The capture information read when the photo was opened is written back. Videos cannot be edited here.

## Delete

Deleting moves items to the recycle bin at the end of the album list. From there you can restore them or delete them for good. Emptying the bin cannot be undone. Replacing a file during copy or move also cannot be undone; the app asks before it overwrites.

## Lock

**Settings → Security** can ask for a PIN, a pattern, or biometrics before you:

- open the app
- show hidden items
- view or change excluded folders
- delete
- open Favorites
- open photo collections

Biometrics always keep a PIN or pattern as a backup. An unlock lasts until you leave the app. Hidden items, once revealed, hide again after 5 minutes. Hidden folders and excluded folders can also be managed from the same page.

## Your data

Favorites, locks, theme, and view options are stored on the device. **Settings → Data** exports or imports everything as one zip, or one category at a time. A damaged file is skipped and never replaces what you already have.

- **Favorites** holds photos and albums you mark; **Photos** holds collections you build from albums or favorites. Deleting a collection keeps the files.
- The video thumbnail cache has a size limit you choose under **Settings → Data → Cache** (50 MB to 3 GB); clearing the cache removes generated thumbnails only, never your photos.

## Look and language

**Settings → Appearance** starts with the theme style: Material 3 Expressive (default), Material 2, or Fluent. Then come theme color, light or dark mode, language, date format, and display options such as the scan bar and floating bottom bar. Viewer gestures, orientation, brightness, and video behavior are in **Settings → Viewing**.

Theme color can follow the wallpaper, use a preset, or take a custom color you enter. Material 2 offers its classic Material 2 / Oxygen palette in two groups with their own saved choice. Fluent offers eight brand colors (blue, teal, green, purple, orange, red, pink, indigo) or your own HEX color. Material 2 uses its own single-accent Material 2 palette (white labels on light fills, dark labels on the lifted dark seeds, flat surfaces without elevation overlay, black 32% sheet scrim, and dedicated viewer matte/chrome roles), and restyles the type, buttons, switches, sliders, text fields, settings rows, top bars, menus, bottom bar, dialogs, snackbar, bottom sheets, search field and date/time picker, with Material 2 tabs, FilterChip-based choice chips and radio treatments in the editor, favorites switch and settings, a standard 56dp Material 2 settings bar, flat 4dp cards with dividers and 56/72dp rows, plus Material 2 motion timing and tooltip styling. The Fluent skin follows Windows 11 settings structure: a canvas page with raised settings cards, section titles above the cards, radio lists for single-choice groups, brand-accented primary buttons and red destructive actions, plus Fluent's own type scale, top bars, inputs, menus, dialogs, bottom sheets, search field, and viewer/editor chrome, and a choice of floating capsule or docked tab bar. Choice chips are Fluent-styled with localized labels; slider, pull-to-refresh and date/time pickers keep the Material 3 host painted with Fluent colors, and an older build that predates Fluent rejects a backup containing Fluent-only settings fields. Light/dark follows the system immediately: a system night-mode change recreates the activity so the platform theme, language wrapper, dialogs and edge-to-edge bars all update together.

## Home screen and other apps

A home-screen widget can show one album’s cover and open that album. Other apps can ask Gallery to view a file, pick a photo or video, edit a photo, or set a wallpaper.

## License

GPL-3.0. See [LICENSE](LICENSE).

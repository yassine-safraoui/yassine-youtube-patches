# Yassine YouTube patches

Small additions to the YouTube Android app, for use with [Morphe](https://morphe.software). This is not a project of Morphe.

This source has only its own patches. Use it next to the patches of Morphe, which are still needed for the usual features such as signing in without root.

## Add it to Morphe

In Morphe Manager, open **Sources**, tap **+** and paste `https://github.com/yassine-safraoui/yassine-youtube-patches`, or open this on your phone:

<a href="https://morphe.software/add-source?github=yassine-safraoui/yassine-youtube-patches">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

Then patch YouTube again.

## Live stream calendar

Tapping **Notify me** on an upcoming live stream or Premiere offers to add it to your calendar. Turning the reminder off offers to remove it. YouTube still sets its own reminder.

- **Adding:** the event has the title, the channel, the link and the planned start, with an alert 10 minutes before. Streams have no planned end, so they last one hour. Premieres last as long as the video.
- **Choosing a calendar:** the first calendar is selected until you change it, and your choice is remembered. If a calendar already has the stream, the next one without it is selected. You are warned before a duplicate is added to the same calendar.
- **Removing:** nothing is removed without asking. Events the patch added are recognized by a hidden marker, their title, start and link. If only the marker or only the link matches, the sheet says that it is not sure and shows what is different. Repeating events are never offered.
- **Permissions:** the calendar permissions are added to the app. Until you allow them, the sheet has an **Allow** button in the place of the calendar, and nothing can be added. After that you see which calendar is used before you add the stream.
- **Privacy:** the start of the stream is requested from YouTube without your account. Nothing is sent anywhere else.

The texts are in English only.

### YouTube versions

The patch is on by default and not limited to certain versions, so a new version of YouTube does not turn it off. It was tested with 21.35.448, together with Morphe Patches 2.7.0.

If a new version of YouTube breaks it, patching stops and names **Live stream calendar**. Turn the patch off, patch again, and [report it](https://github.com/yassine-safraoui/yassine-youtube-patches/issues/new/choose).

## Patches list

<!-- PATCHES_START -->
> **[v1.0.0](https://github.com/yassine-safraoui/yassine-youtube-patches/releases/tag/v1.0.0)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**1 patch** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**YouTube**](PATCHES.md#youtube-comgoogleandroidyoutube) | 1 | — | [`com.google.android.youtube`](https://play.google.com/store/apps/details?id=com.google.android.youtube) |
<!-- PATCHES_END -->

## Development

`./gradlew :patches:buildAndroid :extensions:youtube:testDebugUnitTest` builds `patches/build/libs/patches-*.mpp` and runs the tests.

| Path | What it has |
|---|---|
| `patches/.../livecalendar/` | Finds the button handler of YouTube, calls the extension from it, and adds the permissions |
| `extensions/youtube/.../livecalendar/` | The code that runs in the app: reading the tap, the calendar and the sheets |

- The patch does not use code of the Morphe patches, because each source is loaded on its own. What it needs of them is copied into the package `app.yassine`, so the two do not clash.
- The reminder commands are the protobuf fields `123790168` (on) and `124510444` (off). Only the top level of a command counts, as the undo message after turning a reminder off contains the "on" command.
- `COMPATIBILITY_YOUTUBE` must not name a version, or Morphe Manager only offers the patch for that version.
- Commit to `dev`. `feat:` and `fix:` commits make a pre-release there, and a stable release once `dev` is merged into `main`. The release workflow writes `CHANGELOG.md`, `PATCHES.md`, `patches-list.json` and `patches-bundle.json`.

## License

[GNU General Public License v3.0](LICENSE), with the additional terms in [NOTICE](NOTICE). Based on [Morphe Patches](https://github.com/MorpheApp/morphe-patches) and its [template](https://github.com/MorpheApp/morphe-patches-template).

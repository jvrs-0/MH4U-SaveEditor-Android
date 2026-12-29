# MH4U Toolbox

**English** · [Bahasa Indonesia](README.id.md)

Unofficial save editor and database for Monster Hunter 4 Ultimate (3DS). Everything runs in the browser; the save file is never uploaded.

**Open the editor:** https://jvrs-0.github.io/MH4U-SaveEditor-Android/

> Beta (v2.0.0). Not every feature is fully tested. Back up the save before overwriting it.

## Features

- **Save Editor:** hunter profile, Item Box, pouches, Equipment Box, active loadout, Palicos, Guild Quests (work in progress)
- **Copy Save:** copy data between saves (merge or replace)
- **Database:** monsters, weapons, armor, quests, items, combining, locations, decorations, skills, Wyporium Trade
- **Languages:** English and Indonesian

**Android app (in development):** [Download APK](https://github.com/jvrs-0/MH4U-SaveEditor-Android/releases) · source on the [`native`](../../tree/native) branch.

## How to use

1. Back up the original save (`user1`, `user2` or `user3`, not `system`).
2. Open the editor and pick the file.
3. Make the changes.
4. Save, download, and overwrite the original file. Keep the original file name.

## Notes

- When moving a `userX` file to another 3DS folder, copy the other files too, including `system`.
- Unknown item IDs or extreme values can create invalid items. Test changes in the game.
- Item and equipment names come from community lists and may contain mistakes.

## Credits

- [mh4edit](https://github.com/Rokumaehn/mh4edit) by Rokumaehn (MIT): save format, equipment icons, name lists
- [MH4U Database](https://github.com/gatheringhallstudios/MonsterHunter4UDatabase) by Gathering Hall Studios / DavianCorp (MIT): skill data, stack limits, database content

Full license texts: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

Monster Hunter and its names, images and icons belong to Capcom. This fan project is not affiliated with Capcom.

## License

[MIT](LICENSE). Third-party components keep their own licenses.

Made by Jvrs.

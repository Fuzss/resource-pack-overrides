# Resource Pack Overrides

A Minecraft mod. Downloads can be found on [CurseForge](https://www.curseforge.com/members/fuzs_/projects)
and [Modrinth](https://modrinth.com/user/Fuzs).

![](banner.png)

## About the project

Resource Pack Overrides is a client-side mod for Minecraft players and mod pack makers that gives you control over the
resource pack selection screen. You can choose which packs are enabled by default, arrange their order, and change how
individual packs are shown or whether they can be selected. Everything is configured in one JSON file, and resource
packs only — data packs are not touched.

## Configuration

Resource Pack Overrides uses a single file, `config/resourcepackoverrides_v3.json`, inside your Minecraft game directory
(for example `.minecraft/config/resourcepackoverrides_v3.json`). When the file is missing, it is created automatically
with sensible defaults: `failed_reloads_per_session` is `5` and `default_overrides.force_compatible` is `true`.

Every field in the file is optional, so you can start with an empty `{}` and add only the sections you need. Edit the
file with a text editor, then restart the game, or turn on `debug` and use the Reload Config button on the resource pack
selection screen to apply changes without restarting. Problems in the file and filters that do not match any pack are
written to the game log.

### Pack ids

Resource packs are referenced by their internal id. Common built-in ids are:

- `vanilla` for Minecraft's default resources
- `programmer_art` for the built-in Programmer Art pack
- `high_contrast` for the built-in High Contrast pack
- `server` for a resource pack downloaded from a server while you are logged in
- `world` for a resource pack bundled with the single-player world you are playing
- `mod_resources` on NeoForge for the shared mod resources pack

On Fabric, each mod's resource pack uses the mod id as its pack id, and mods may also register additional built-in pack
ids. Mod resource packs on either loader are managed by the loader.

Resource packs placed in your `resourcepacks` folder use `file/<file name>`, including the file extension. For example,
`.minecraft/resourcepacks/MyPack.zip` has the id `file/MyPack.zip`.

The easiest way to see the ids available to you is to enable `debug` and click the Export button on the resource pack
selection screen. The exported file lists every pack you can target under `pack_overrides`, so you can copy the ids you
need into your own config. Warnings about packs or filters that cannot be found also appear in the game log.

### Filters

A filter picks one or more resource packs. The simplest form is an exact pack id string:

```json
"file/MyPack.zip"
```

You can also use a pattern object, where `pattern` is a regular expression matched against the whole pack id, not just
part of it:

```json
{
  "type": "pattern",
  "pattern": "file/Team_.*\\.zip"
}
```

Filters can be used in `default_packs`, in the `packs` field of a `pack_overrides` entry, and in the `packs` field of a
placement. `default_packs` is an array of filters. `pack_overrides[].packs` and placement `packs` accept either one
filter or a non-empty array of filters. If a filter does not match any available pack, the mod logs a warning and skips
it.

Here is an example `pack_overrides` entry using both a plain filter and a pattern filter:

```json
{
  "packs": [
    "vanilla",
    {
      "type": "pattern",
      "pattern": "file/Team_.*\\.zip"
    }
  ],
  "overrides": {
    "force_compatible": true
  }
}
```

### Top-level fields

All top-level fields are optional. `resourcepackoverrides_v3.json` contains the following fields:

| Field                        | Allowed Values       | Description                                                                                                                              |
|------------------------------|----------------------|------------------------------------------------------------------------------------------------------------------------------------------|
| `failed_reloads_per_session` | Non-negative integer | How many times per session the mod may fall back to `default_packs` after resource pack loading fails before giving up. Defaults to `5`. |
| `default_packs`              | Array of filters     | The default selection and order for resource packs. See [Default packs and order](#default-packs-and-order).                             |
| `default_overrides`          | Override object      | Overrides applied to every resource pack before `pack_overrides`. Uses the fields in [Overrides](#overrides).                            |
| `pack_overrides`             | Array of entries     | Ordered rules that match resource packs and override individual packs. See [Overrides](#overrides).                                      |
| `debug`                      | `true`, `false`      | Defaults to `false`. Shows the debug buttons on the resource pack selection screen. See [Debug tools](#debug-tools).                     |

### Default packs and order

`default_packs` is an ordered list of filters. The order in the list is the top-to-bottom order on the resource pack
selection screen: the first entry ends up at the top of the selected list and the last entry ends up at the bottom.

The list is used when `options.txt` has no resource pack selection yet (a fresh install or an empty selection), when
resource pack loading fails and the game clears the selection, and when you click Restore Default Packs with `debug`
enabled. During normal play the selection and order stored in `options.txt` are kept; `default_packs` is not reapplied
on every launch.

If resource pack loading keeps failing, the game resets the selection to an empty state. The mod tries to restore your
defaults so packs you rely on stay enabled, but only up to `failed_reloads_per_session` recovery attempts per session so
a broken pack cannot trap you in a loop. `5` attempts is a good default; raise or lower it as needed.

```json
{
  "default_packs": [
    "vanilla",
    "file/MyPack.zip"
  ]
}
```

Built-in packs can be included too, for example to place `vanilla` at a specific spot in the order.

### Overrides

`default_overrides` is applied to every resource pack first. `pack_overrides` is an ordered array of entries in this
form:

```json
{
  "packs": "file/MyPack.zip",
  "overrides": {
    "selection": "always_on"
  }
}
```

Entries are checked in array order. When several entries match the same pack, their fields are merged top to bottom and
the last present value wins per field. Fields you leave out keep the pack's own value, or an earlier value inherited
from `default_overrides`.

Both `default_overrides` and each entry's `overrides` object accept the same optional fields:

| Field              | Allowed Values                                                                  | Description                                                                                                                                                                                                                                                               |
|--------------------|---------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `title`            | Plain text or Minecraft text component                                          | Replaces the title shown for the pack. You can write plain text like `"Vanilla Assets"`, or a JSON component such as `{"text": "Vanilla Assets"}` or `{"translate": "pack.world.title"}`.                                                                                 |
| `description`      | Plain text or Minecraft text component                                          | Replaces the description shown for the pack, in the same format as `title`.                                                                                                                                                                                               |
| `default_position` | `top`, `bottom`                                                                 | The end of the selected list where the pack is inserted when it is enabled or automatically activated.                                                                                                                                                                    |
| `selection`        | `editable`, `disabled`, `always_on`, or `{"type": "always_on", "hidden": true}` | `editable` leaves the pack as a normal pack you can turn on and off. `disabled` hides it from the screen and keeps it turned off. `always_on` makes the pack required and always active. `hidden: true` keeps an `always_on` pack active while hiding it from the screen. |
| `placement`        | `{"type": "before", "packs": ...}` or `{"type": "after", "packs": ...}`         | Positions the pack relative to another selected pack. The anchor uses the same filter syntax. Placement only applies while the anchor pack is selected; an anchor that matches no pack logs a warning, and cycles log a warning and are ignored.                          |
| `force_compatible` | `true`, `false`, or omitted                                                     | `true` treats the pack as compatible and removes incompatibility warnings. `false` clears an inherited `true` from `default_overrides`, returning to the pack's normal compatibility. Omit it to keep the inherited or pack value.                                        |
| `unlock_position`  | `true`, `false`, or omitted                                                     | `true` unlocks the pack so it can be moved up and down in the selected list instead of staying fixed. `false` clears an inherited `true` from `default_overrides`. Omit it to keep the inherited or pack value.                                                           |

`vanilla` and NeoForge's `mod_resources` cannot be disabled; selection overrides that would turn them off are ignored
with a warning in the log, while other overrides still apply. Packs hidden by the game or loader, including loader
child packs, are not normal override targets and are skipped.

### Debug tools

Set `"debug": true` in `resourcepackoverrides_v3.json` to show three small buttons around the search box on the resource
pack selection screen:

- **Reload Config** reads the config file again and applies it immediately, including whether the debug buttons should
  stay visible. Warnings are written to the log and summarized in a toast.
- **Restore Default Packs** resets the selection to `default_packs` and refreshes the screen.
- **Export** writes a reference config containing a `pack_overrides` entry for every pack you can target, sorted by
  filter. A normal click exports the active/current values to `resourcepackoverrides_active_v3.json`. Holding Alt
  changes the tooltip to Export Default Config and exports the pack's original/default values to
  `resourcepackoverrides_defaults_v3.json` instead. Neither export modifies your main `resourcepackoverrides_v3.json`
  file.

Turn `debug` off and reload or restart the game to hide the buttons again.

### Complete example

Example `config/resourcepackoverrides_v3.json`:

```json
{
  "failed_reloads_per_session": 5,
  "default_packs": [
    "vanilla",
    "file/MyPack.zip",
    {
      "type": "pattern",
      "pattern": "file/Team_.*\\.zip"
    }
  ],
  "default_overrides": {
    "force_compatible": true
  },
  "pack_overrides": [
    {
      "packs": "vanilla",
      "overrides": {
        "title": "Vanilla Assets",
        "description": {
          "text": "Resource pack from Minecraft"
        }
      }
    },
    {
      "packs": [
        "file/MyPack.zip",
        {
          "type": "pattern",
          "pattern": "file/Team_.*\\.zip"
        }
      ],
      "overrides": {
        "default_position": "top",
        "selection": {
          "type": "always_on",
          "hidden": true
        },
        "force_compatible": false,
        "unlock_position": true,
        "description": "Bundled with this mod pack"
      }
    },
    {
      "packs": "high_contrast",
      "overrides": {
        "selection": "disabled"
      }
    },
    {
      "packs": "server",
      "overrides": {
        "default_position": "bottom",
        "selection": "always_on",
        "placement": {
          "type": "after",
          "packs": "file/MyPack.zip"
        },
        "force_compatible": true,
        "unlock_position": false
      }
    },
    {
      "packs": "world",
      "overrides": {
        "placement": {
          "type": "before",
          "packs": "vanilla"
        },
        "title": {
          "translate": "pack.world.title"
        }
      }
    }
  ],
  "debug": true
}
```

### Schema changelog

- `3`: Current format.
- `1`, `2`: Legacy formats.

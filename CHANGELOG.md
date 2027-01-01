# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [v26.4.2-mc26.4.x] - 2027-01-02

### Added

- Add ordered `pack_overrides` rules with exact pack id and `pattern` filters, merging matching entries per field
- Add `selection` override modes `editable`, `disabled` and `always_on` with optional `hidden`
- Add `placement` overrides for positioning packs `before` or `after` another pack
- Add `unlock_position` override for unlocking fixed pack positions independently of selection
- Add `debug` mode with buttons on the resource pack selection screen to reload the config, restore default packs
  and export the active or default configuration
- Convert legacy schema 1 and 2 configs automatically to schema 3 in `config/resourcepackoverrides_v3.json`

### Changed

- Rework configuration around schema 3 in `config/resourcepackoverrides_v3.json`
- Rework `default_packs` into an ordered list of pack filters
- Apply fallback `default_packs` only when no selection exists, after failed resource pack loading and when restoring
  defaults instead of on every launch
- Use lowercase `top` and `bottom` values for `default_position`
- Allow `force_compatible` to be cleared per pack with `false` when enabled in `default_overrides`
- Keep hidden always-on packs enabled while hiding them from the resource pack selection screen
- Keep the selected packs and order from `options.txt` during normal play while reconciling them with configured rules
- Protect `vanilla` and NeoForge `mod_resources` from being disabled or dropped while still applying their other
  overrides
- Skip loader-hidden and loader child packs as override targets and keep child packs grouped with their parent pack
- Replace modifier-key debug shortcuts with the `debug` screen buttons and toast notifications

### Removed

- Remove legacy `pack_overrides` groups and the `fixed_position`, `required` and top-level `hidden` fields
- Remove debug shortcuts for reloading, pack id tooltip, copying pack ids and restoring default packs

## [v26.4.1-mc26.4.x] - 2026-12-21

### Changed

- Update to Minecraft 26.4.1

### Fixed

- Re-generate in-game config screen translations

## [v26.4.0-mc26.4.x] - 2026-12-12

### Changed

- Update to Minecraft 26.4.x

---
id: configuration-schema
title: Configuration Schema
sidebar_label: Configuration Schema
---

# Configuration Schema

The `export-config.json` file defines the export and import configurations for the Tag CICD Module. This page provides the JSON schema for the configuration file, which you can use to validate your setup or understand the available options.

## Schema Definition

Below is the JSON schema for `export-config.json`:

```json
{
    "$schema": "http://json-schema.org/draft-07/schema#",
    "title": "Tag CICD Configuration",
    "description": "Configuration for tag export/import with CI/CD support",
    "type": "array",
    "items": {
        "type": "object",
        "required": [
            "provider",
            "baseTagPath",
            "sourcePath",
            "collisionPolicy"
        ],
        "properties": {
            "provider": {
                "type": "string",
                "description": "The Ignition tag provider name"
            },
            "baseTagPath": {
                "type": "string",
                "description": "The base tag path to export from or import to. Can be empty string for provider root, or a path like 'Production/Line1'. Special value '_types_' targets UDT definitions."
            },
            "sourcePath": {
                "type": "string",
                "description": "The file or directory path to save tags to or import tags from"
            },
            "collisionPolicy": {
                "type": "string",
                "enum": [
                    "a",
                    "m",
                    "o",
                    "d"
                ],
                "description": "The collision policy to use for imports (a=abort, m=merge, o=overwrite, d=delete-and-replace)"
            },
            "exportMode": {
                "type": "string",
                "enum": [
                    "singleFile",
                    "individualFiles",
                    "structuredByType"
                ],
                "description": "The export mode to use for exporting and importing tags",
                "default": "individual"
            },
            "excludeUdtDefinitions": {
                "type": "boolean",
                "description": "Whether to exclude UDT definitions (_types_ folder) when exporting",
                "default": false
            },
            "skipStartupImportIfTagsExist": {
                "type": "boolean",
                "description": "Whether to skip importing on startup if tags already exist in the baseTagPath",
                "default": false
            },
            "udtInstanceMode": {
                "type": "string",
                "enum": [
                    "all",
                    "minimalAllowOverride",
                    "minimalSkipOverride"
                ],
                "description": "Controls how UDT instance member tags are exported. 'all' keeps all members (Ignition default), 'minimalAllowOverride' strips non-overridden members, 'minimalSkipOverride' removes accidental overrides for all members but retains udt parameters.",
                "default": "all"
            }
        }
    }
}
```

## Usage

You can use this schema to validate your `export-config.json` file using a JSON schema validator, such as [Ajv](https://ajv.js.org/) or an online tool like [JSON Schema Validator](https://www.jsonschemavalidator.net/). This ensures your configuration adheres to the expected structure.

### Example Configuration

Here's an example `export-config.json` that conforms to the schema and shows different usage patterns:

```json
[
    {
        "provider": "default",
        "baseTagPath": "",
        "sourcePath": "data/tags/full-backup.json",
        "collisionPolicy": "o",
        "exportMode": "singleFile",
        "skipStartupImportIfTagsExist": true
    },
    {
        "provider": "default",
        "baseTagPath": "_types_",
        "sourcePath": "data/tags/udt-definitions",
        "collisionPolicy": "o",
        "exportMode": "individualFiles"
    },
    {
        "provider": "default",
        "baseTagPath": "Production/Line1",
        "sourcePath": "data/tags/line1",
        "collisionPolicy": "m",
        "exportMode": "individualFiles",
        "excludeUdtDefinitions": true
    },
    {
        "provider": "individual",
        "baseTagPath": "",
        "sourcePath": "data/tags/structured",
        "collisionPolicy": "o",
        "exportMode": "structuredByType",
        "udtInstanceMode": "minimalAllowOverride"
    }
]
```

## Field Descriptions

- **`provider`**: The name of the Ignition tag provider (e.g., `default`). Required.
- **`baseTagPath`**: The tag path to export from or import to. Use empty string `""` for provider root, a path like `"Production/Line1"` for specific folders, or `"_types_"` for UDT definitions only. Required.
- **`sourcePath`**: The file or directory path where tags are saved or loaded from (e.g., `/path/to/export`). Required.
- **`collisionPolicy`**: Defines how to handle tag conflicts during import:
  - `a` (abort): Abort the import if conflicts are found.
  - `m` (merge): Merge new tags with existing ones, preserving unchanged properties.
  - `o` (overwrite): Overwrite existing tags with new ones.
  - `d` (delete-and-replace): Delete existing tags and replace with new ones.
- **`exportMode`**: Specifies the export format:
  - `singleFile`: Export all tags to a single JSON file.
  - `individualFiles`: Export each tag to its own file.
  - `structuredByType`: Export tags into a directory structure based on type.
- **`excludeUdtDefinitions`**: If `true`, excludes UDT definitions (`_types_` folder) from exports. Defaults to `false`.
- **`skipStartupImportIfTagsExist`**: If `true`, skips importing on startup if tags already exist in the `baseTagPath`. Defaults to `false`.
- **`udtInstanceMode`**: Controls how UDT instance member tags are handled during export:
  - `all` (default): Keeps all member tags, matching Ignition's native behavior.
  - `minimalAllowOverride`: Strips member tags that have no overrides. UDT Instance `parameters` are always preserved at any depth. Significantly reduces diff noise in version control.
  - `minimalSkipOverride`: Strips all member tag overrides to ensure UDT Instances are never overriden. This includes memory tag values. Ensures no accidental overrides are maintained.

## Next Steps

- Learn how to set up your configuration file in [Basic Setup](./basic-setup).
- Explore export options in [Tag Export](../tag-export/export-modes).

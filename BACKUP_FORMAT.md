# Dukaan Saathi backup format

The portable backup is a ZIP archive with `formatVersion: 1`.

## Archive entries

- `manifest.json` — format/app versions, UTC creation time, record counts, per-image byte size/dimensions/MIME type, and SHA-256 checksums.
- `catalogue.json` — products, categories, aliases and price history, including stable UUIDs and parent relationships.
- `images/<filename>` — JPEG product/category photos. Database image references contain only relative managed filenames.

The manifest hashes every catalogue/image entry and records the dimensions, MIME type and byte size for each photo. Restore checks those values against the actual decoded image before accepting it. It rejects unknown archive paths, duplicate entries, unsupported format versions, checksum mismatches, missing referenced images, invalid relationships, duplicate identifiers, category cycles, invalid prices, and malformed/oversized images. Limits are 100 MB for catalogue JSON, 50 MB per image, 1 GB total uncompressed input, 12,000 pixels per image edge, and 100,002 archive entries.

## Restore behavior

Restore uses absolute replacement: rows absent from the incoming snapshot are removed. The app validates and stages the archive before displaying a summary and asking for confirmation. It creates an internal safety ZIP, swaps staged images, and replaces Room rows in a transaction. A small internal recovery marker lets the app roll back from the safety ZIP if the process stops mid-replacement. Re-restoring the same archive preserves IDs and does not append duplicates.

## Compatibility

Stable identifiers and relative image names allow a backup to move between devices. Future format changes must increment `formatVersion`, add conversion code, and retain compatibility tests. Do not change this format without migration and recovery tests.

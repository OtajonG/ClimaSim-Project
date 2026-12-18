# Orbital datasets and attribution

Downloaded 2026-12-17. The application reads these files as UTF-8 streams from the classpath and retains annual aggregates and compact orbit-shell summaries only.

| File | Source / organization | Notes |
| --- | --- | --- |
| `satcat.csv` | [CelesTrak SATCAT](https://celestrak.org/satcat/search.php) | Object launch/decay dates, object type, status and orbital elements. Catalog snapshots are not complete calendar-year counts. |
| `currentcat.tsv` | [GCAT](https://planet4589.org/space/gcat/data/) by Jonathan McDowell | Current object catalog and lifecycle dates; orbit/status fields may be absent or approximate. |
| `launchlog.tsv` | [GCAT](https://planet4589.org/space/gcat/data/) by Jonathan McDowell | Multiple payload rows can share one launch tag; annual launch events are deduplicated by tag. |
| `low-earth-orbits-objects.csv` | [Our World in Data](https://ourworldindata.org/grapher/low-earth-orbits-objects), using US Space Force data | Debris is grouped by parent object's launch date. It is not a breakup-year time series. |
| `space-objects-by-orbit.csv` | [Our World in Data](https://ourworldindata.org/grapher/space-objects-by-orbit), using US Space Force data | Payload and rocket-body counts by orbit regime. |
| `yearly-number-of-objects-launched-into-outer-space.csv` | [Our World in Data](https://ourworldindata.org/grapher/yearly-number-of-objects-launched-into-outer-space), using UNOOSA data | The loader retains `Entity=World` only; other rows are country/organization subtotals. |
| `cumulative-number-of-objects-launched-into-outer-space.csv` | [Our World in Data](https://ourworldindata.org/grapher/cumulative-number-of-objects-launched-into-outer-space), using UNOOSA data | The loader retains `Entity=World` only; other rows are country/organization subtotals. |

GCAT data is licensed under CC-BY 4.0. Required attribution: **data from GCAT (J. McDowell, planet4589.org/space/gcat)**. The bundled catalog snapshot includes 2026 records, but 2026 is treated as a partial calendar year and excluded from complete-year model training. The multi-shell future rollouts are educational surrogates, not operational NASA/ESA predictions.

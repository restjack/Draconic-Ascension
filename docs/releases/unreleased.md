<!--
Notes for the next release, gathered as changes are merged. At release time copy into docs/releases/<version>.md
following TEMPLATE.md, and delete this file.
-->
## Changes

- JEI no longer finds blocks and items by their old names (Crystal Catalyst, Rift Terminal, Rift Tablet, Dislocator
  Pedestal and Tablet, Rift Meter, Core Monitor and the others renamed in 1.10.0); search by the new names (#170).
- The Monitor on a Draconic Reactor: flow numbers that run off the scale (a full field, a meltdown) read 0 instead of
  "-9.22E OP/t"; the Jade line says "fuel used" (#15).

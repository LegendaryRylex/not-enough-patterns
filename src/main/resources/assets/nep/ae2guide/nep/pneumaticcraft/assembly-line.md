---
navigation:
  title: Assembly Line
  icon: pneumaticcraft:assembly_controller
  parent: nep/pneumaticcraft/index.md
  position: 35
item_ids:
  - nep:assembly_line_pattern
---
# <Color id="gold">Assembly Line</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Assembly Line</Color>

  <ItemImage id="pneumaticcraft:assembly_controller" scale="2"/>

  An Assembly Controller takes patterns straight from a Pattern Provider. Each push puts one craft's input on the Assembly Platform, and the line runs it as if the import IO Unit had brought it.
</Column>

<Recipe id="nep:module_status/assembly_line"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

<GameScene zoom="4">
  <Block id="pneumaticcraft:assembly_platform" x="1" z="1"/>
  <Block id="pneumaticcraft:assembly_io_unit_import" x="0" z="1"/>
  <Block id="pneumaticcraft:assembly_io_unit_export" x="2" z="1"/>
  <Block id="pneumaticcraft:assembly_drill" x="1" z="0"/>
  <Block id="pneumaticcraft:assembly_controller" x="2" z="0"/>
  <Block id="ae2:pattern_provider" x="3" z="0"/>
</GameScene>

* Build the Assembly Line the way PneumaticCraft's own manual describes, with both IO Units, and install the program for the recipes you want in the <ItemLink id="pneumaticcraft:assembly_controller"/>.
* Put a Pattern Provider against the Assembly Controller and fill it with <ItemLink id="nep:assembly_line_pattern"/>s.
* The import IO Unit needs no chest. Inputs go straight onto the Platform.
* The export IO Unit drops each result into an inventory beside it, diagonals included. A Pattern Provider there sends it back to the network, so one Provider that touches both the Assembly Controller and the export IO Unit does both jobs.
* With an <ItemLink id="nep:import_card"/> in the Provider, the export IO Unit is skipped. The Provider collects each result straight off the Platform as soon as the drill or laser finishes, so it only needs to touch the Assembly Controller. The export IO Unit still has to be built, since the Assembly Controller reports a problem without it.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How a Push Works</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* An Assembly Line works on one item at a time, so each push carries one craft. The next push waits until the Platform is empty and every arm and IO Unit has gone idle.
* The Assembly Controller only takes patterns its installed program can craft. Swap the program to change which patterns it takes.
* Nothing is pushed while the Assembly Controller reports a problem, such as a missing machine or less than 3.5 bar of air.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Pattern Encoding</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Open a Pattern Encoding Terminal, pick a recipe in JEI's Assembly category and press **+**.
* Encoding turns it into an <ItemLink id="nep:assembly_line_pattern"/> naming that one recipe.
* A plain Processing Pattern with the same input and output works too.

<ItemImage id="minecraft:air" scale="0.5"/>

---
navigation:
  title: Pressure Chamber Controller
  icon: nep:pressure_chamber_controller
  parent: nep/pneumaticcraft/index.md
  position: 40
item_ids:
  - nep:pressure_chamber_controller
  - nep:pressure_chamber_pattern
---
# <Color id="gold">Pressure Chamber Controller</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Pressure Chamber Controller</Color>

  <ItemImage id="nep:pressure_chamber_controller" scale="2"/>

  Runs Pressure Chamber patterns on a Pressure Chamber you built. It feeds a whole recipe in through the chamber's import Interface, waits for the chamber to press it, and takes the results back out through the export Interface.
</Column>

<Recipe id="nep:module_status/pressure_chamber_controller"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Build the chamber the way PneumaticCraft's own manual describes, with two <ItemLink id="pneumaticcraft:pressure_chamber_interface"/>s in its walls: one in import mode and one in export mode.
* Use a <ItemLink id="nep:linker"/> on the Controller to set it up for Pressure Chamber, then use it on any wall or Valve of the chamber. Use it on the Controller again to sync. The chamber must be within <nep:ConfigValue name="pneumaticcraftControllerLinkRange"/> blocks of the Controller.
* Look at a linked Controller, or use it, to see its links. Green lines run to inputs, red lines to outputs and yellow lines to everything else.
* Put a Pattern Provider against the Controller and fill it with <ItemLink id="nep:pressure_chamber_pattern"/>s. The Controller joins the ME network through its own grid connection and returns finished items to the Provider on its own.
* The chamber still needs air. Pump it up to the pressure the recipe asks for.
* Keep the export Interface's outer face clear. An Interface pushes its results into whatever it faces, and then the Controller never sees them.

<Recipe id="nep:pressure_chamber_controller"/>

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How It Crafts</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.35"/>

1) The Controller picks a queued recipe and takes its ingredients out of the input buffer. It batches as many crafts as fit in one stack of each ingredient.

2) It feeds one stack at a time into the import Interface, waiting for the doors to cycle between stacks. The Interface only opens with enough pressure in the chamber.

3) The chamber presses the recipe. The Controller pulls each result out of the export Interface into its output buffer.

4) Once every result of the batch is out, the crafts count as done and the next recipe starts.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Pattern Encoding</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Open a Pattern Encoding Terminal, pick a recipe in JEI's Pressure Chamber category and press **+**.
* Encoding turns it into a <ItemLink id="nep:pressure_chamber_pattern"/> naming that one recipe.
* A plain Processing Pattern with the same inputs and outputs works too.
* Enchanting and disenchanting in the chamber have no fixed result, so they can't be encoded.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Screen</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* The third line shows the chamber's pressure, and the pressure the recipe inside it needs.
* The input buffer only accepts items a pending recipe still needs.
* **Clear Pending Recipes** drops every craft the Controller still owes, puts any ingredients not yet fed back in the buffer, and cancels the crafting jobs on the network that were waiting on it.
* **Empty Buffers** returns everything staged to your inventory.
* A Comparator beside the block reads the output buffer.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">If Nothing Happens</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* **Chamber not formed.** The linked chamber is broken or unfinished.
* **No import Interface** or **No export Interface.** The chamber's walls need one Interface in each mode.
* **Pressure too low.** Pump more air into the chamber.
* The Controller must be on a powered ME network, and it takes up <nep:ConfigValue name="pneumaticcraftControllerChannels"/> channels.

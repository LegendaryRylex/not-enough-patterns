---
navigation:
  title: PneumaticCraft
  icon: pneumaticcraft:thermopneumatic_processing_plant
  parent: nep/nep-index.md
  position: 97
---
# <Color id="aqua">PneumaticCraft</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="aqua">PneumaticCraft</Color>

  <ItemImage id="pneumaticcraft:thermopneumatic_processing_plant" scale="2"/>

  Encodes PneumaticCraft's fluid machines as patterns and lets a Pattern Provider push them straight into the machine. Each push goes to the right tank or slot, and a machine only takes a pattern when it will run that exact recipe.

  Two Controllers run the bigger setups: the Pressure Chamber and Amadron. The Pressure Matrix replaces the Pressure Chamber, Fluid Mixer, Thermopneumatic Processing Plant, UV Light Box and Etching Tank with one block.
</Column>

<Recipe id="nep:module_status/pneumaticcraft"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Supported Machines</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

| Process | Setup | Pattern |
|---|---|---|
| <ItemImage id="pneumaticcraft:thermopneumatic_processing_plant" scale="0.5"/> Thermopneumatic Processing | A Pattern Provider against the plant | Thermopneumatic Pattern |
| <ItemImage id="pneumaticcraft:fluid_mixer" scale="0.5"/> Fluid Mixing | A Pattern Provider against the mixer | Fluid Mixing Pattern |
| <ItemImage id="pneumaticcraft:refinery" scale="0.5"/> Refining | A Pattern Provider against the Refinery Controller | Refining Pattern |
| <ItemImage id="pneumaticcraft:pressure_chamber_valve" scale="0.5"/> Pressure Chamber | A [Pressure Chamber Controller](/nep/pneumaticcraft/pressure-chamber-controller.md) linked to the chamber | Pressure Chamber Pattern |
| <ItemImage id="pneumaticcraft:assembly_controller" scale="0.5"/> [Assembly Line](/nep/pneumaticcraft/assembly-line.md) | A Pattern Provider against the Assembly Controller | Assembly Line Pattern |
| <ItemImage id="pneumaticcraft:amadron_tablet" scale="0.5"/> Amadron | An [Amadron Controller](/nep/pneumaticcraft/amadron-controller.md) | Amadron Pattern |
| <ItemImage id="pneumaticcraft:pressure_chamber_valve" scale="0.5"/> Pressure Chamber, Fluid Mixing and Thermopneumatic | A [Pressure Matrix](/nep/pneumaticcraft/pressure-matrix.md) | Pressure Chamber Pattern, Fluid Mixing Pattern, Thermopneumatic Pattern |
| <ItemImage id="pneumaticcraft:etching_tank" scale="0.5"/> UV exposure and etching | A [Pressure Matrix](/nep/pneumaticcraft/pressure-matrix.md) | Etching Pattern |

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Encoding Module</Color>

  <ItemImage id="nep:pneumaticcraft_encoding_module" scale="1.5"/>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

On a server that turns on **Require Decoder**, PneumaticCraft patterns only encode on a network whose [Pattern Decoder](/nep/pattern-decoder.md) carries this module. Without it they encode as plain Processing Patterns.

<Recipe id="nep:pneumaticcraft_encoding_module"/>

<ItemImage id="minecraft:air" scale="0.5"/>

<SubPages icons={true} />

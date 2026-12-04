---
navigation:
  title: Pressure Matrix
  icon: nep:pressure_matrix
  parent: nep/pneumaticcraft/index.md
  position: 70
item_ids:
  - nep:pressure_matrix
  - nep:etching_pattern
  - nep:thermopneumatic_pattern
categories:
  - Matrices
---
# <Color id="gold">Pressure Matrix</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Pressure Matrix</Color>

  <ItemImage id="nep:pressure_matrix" scale="2"/>

  One block that runs Pressure Chamber recipes, Fluid Mixer recipes, Thermopneumatic Processing Plant recipes and PCB etching. It needs no chamber to build, no Fluid Mixer, no plant, no UV Light Box and no Etching Tank, only air from a neighbouring block and heat from any PneumaticCraft heat source.

  You make it in a Pressure Chamber at 4 bar from a [Pressure Chamber Controller](/nep/pneumaticcraft/pressure-chamber-controller.md), four <ItemLink id="nep:matrix_circuitry"/>, a Molecular Assembler, two Pneumatic Cylinders, two Printed Circuit Boards, a Fluid Mixer, a UV Light Box, an Etching Tank and a Thermopneumatic Processing Plant.
</Column>

<Recipe id="nep:module_status/pressure_matrix"/>

<RecipeFor id="nep:pressure_matrix" fallbackText="Pressure Chamber at 4 bar: Pressure Chamber Controller, 4 Matrix Circuitry, Molecular Assembler, 2 Pneumatic Cylinders, 2 Printed Circuit Boards, Fluid Mixer, UV Light Box, Etching Tank and Thermopneumatic Processing Plant."/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

<GameScene zoom="5">
  <Block id="nep:pressure_matrix" z="0"/>
  <Block id="ae2:pattern_provider" z="1"/>
  <Block id="pneumaticcraft:pressure_tube" x="1"/>
</GameScene>

* Put a Pattern Provider against any face and fill it with <ItemLink id="nep:pressure_chamber_pattern"/>s, <ItemLink id="nep:fluid_mixing_pattern"/>s, <ItemLink id="nep:thermopneumatic_pattern"/>s and <ItemLink id="nep:etching_pattern"/>s. Pressure Chamber and Fluid Mixing Patterns also run on a Pressure Chamber Controller and on a Fluid Mixer, and Thermopneumatic Patterns on a Thermopneumatic Processing Plant.
* Feed it air through another face: a pressure tube, a machine that holds air, or Applied Pneumatics' ME Pressure Interface. The Matrix has no air tank of its own.
* A pressure tube that ends at the Matrix leaks air from its open end. Run the tube past the Matrix, or put a machine that holds air against it.
* The Matrix joins the ME network through its own grid connection and returns finished items and fluids to the Provider on its own. It needs no **Import Card**.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How It Crafts</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* **Pressure comes from the neighbour.** The Matrix reads every air handler touching it and uses the one with the most pressure. A craft only moves forward while that handler holds the recipe's pressure. A vacuum recipe needs the pressure below the recipe's instead.
* **Air is spent as the craft runs.** A Pressure Chamber recipe uses <nep:ConfigValue name="pneumaticcraftMatrixChamberAir"/>mL for every bar it needs. A Fluid Mixer recipe uses what a Fluid Mixer would at the recipe's pressure. Etching a board uses <nep:ConfigValue name="pneumaticcraftMatrixPcbAir"/>mL and needs at least 1 bar, as a UV Light Box does.
* **Crafts run in batches.** One run takes up to 64 crafts of the same recipe, as many as have their ingredients staged and fit in the outputs. A Pressure Chamber run takes <nep:ConfigValue name="pneumaticcraftMatrixCraftTicks"/> ticks, and its air cost grows with the batch. A Fluid Mixer run takes the recipe's own processing time for every craft in it.
* **Fluids have tanks of their own.** Two input tanks hold Fluid Mixer fluids and Etching Acid, and two output tanks hold Fluid Mixer results, <nep:ConfigValue name="pneumaticcraftMatrixTankCapacity"/>mB each.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Heat</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

The Matrix is a heat exchanger. Any PneumaticCraft heat source touching it warms it, and it cools toward its surroundings when nothing does. The screen shows its temperature in degrees Celsius.

* **Etching follows the temperature.** A board takes about 2.5 minutes to etch when the Matrix is cold and about 30 seconds when it is hot, as in an Etching Tank. Working cools the Matrix, so a hot one needs its heat source to stay hot.
* **Boards etch side by side.** Up to <nep:ConfigValue name="pneumaticcraftMatrixEtchingSlots"/> boards etch at once, and each leaves as soon as it is done.
* **Thermopneumatic recipes need their temperature range.** The Matrix waits while it is too cold or too hot. Above the recipe's minimum they run faster, up to 2.5 times as fast, and they use heat and air as a Thermopneumatic Processing Plant does.
* **Fluid Mixer recipes ignore temperature.** They take their own processing time.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">PCB Etching</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

An Empty PCB goes in with 100mB of Etching Acid, and an Unassembled PCB comes out. To encode one, open a Pattern Encoding Terminal, pick a recipe in the recipe viewer's Etching Tank category and press **+**. The pattern turns into an <ItemLink id="nep:etching_pattern"/>.

The Matrix exposes each board to <nep:ConfigValue name="pneumaticcraftMatrixUvExposure"/>% before etching it, and PneumaticCraft's own rule decides whether it comes out whole. At 90%, 91 boards in 100 come out whole. At 100%, none fail.

* A failed board goes to the ME network as a Failed PCB.
* The Matrix then pulls a fresh board and fresh acid and tries again, so the job still ends with every board it owes.
* When the network cannot take the Failed PCB, it waits in the output buffer.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Screen</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* The readout names what is being made, how many crafts are queued, and the pressure beside the Matrix against what the recipe needs.
* The four tanks sit right of the input slots: the two input tanks first, then the two output tanks. The gauge on the far right shows the pressure.
* The three buttons clear the pending jobs, empty the buffers into your inventory, and open this page.
* A Comparator beside the Matrix reads the output buffer.
* Input slots only accept what the Matrix is short of, so a hopper can top it up without filling it.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Crafting By Hand</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

You can start a Pressure Chamber recipe from your own inventory. Open the Matrix, find the recipe in the recipe viewer and press its transfer button. The ingredients leave your inventory and the craft queues like any other.

* Fluid Mixer recipes and etching cannot be started by hand.
* Holding shift queues as many crafts as your inventory can pay for, up to 64.
* The finished items wait in the output buffer for you to take.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">If Nothing Happens</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* **No air supply.** Nothing touching the Matrix holds air.
* **Pressure too low.** The air handler beside the Matrix is below the recipe's pressure. Pump more air in.
* **Too cold or too hot.** A Thermopneumatic recipe is outside its temperature range. Put a heat source against the Matrix, or let it cool.
* **Output buffer full.** A run waits at the end until its results fit.
* **Two recipes for one result.** Only one recipe per result can be queued at a time. A second pattern making the same thing another way is refused until the first finishes.
* The Matrix must be on a powered ME network, and it takes up <nep:ConfigValue name="pneumaticcraftMatrixChannels"/> channels.

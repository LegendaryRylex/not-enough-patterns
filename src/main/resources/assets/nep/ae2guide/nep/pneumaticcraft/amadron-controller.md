---
navigation:
  title: Amadron Controller
  icon: nep:amadron_controller
  parent: nep/pneumaticcraft/index.md
  position: 60
item_ids:
  - nep:amadron_controller
  - nep:amadron_pattern
---
# <Color id="gold">Amadron Controller</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Amadron Controller</Color>

  <ItemImage id="nep:amadron_controller" scale="2"/>

  Places Amadron orders from patterns. A drone flies in to collect the payment from the Controller, and a second drone delivers the goods back into it.
</Column>

<Recipe id="nep:module_status/amadron_controller"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Place the Controller where drones can fly to it. It needs no link and no Amadron Tablet.
* Put a Pattern Provider against it and fill it with <ItemLink id="nep:amadron_pattern"/>s. The Controller joins the ME network through its own grid connection and returns finished items to the Provider on its own.
* Orders go out in the name of whoever placed the Controller.
* Keep the chunk loaded until the goods arrive.

<Recipe id="nep:amadron_controller"/>

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How It Orders</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.35"/>

1) The Controller orders as many units of a queued trade as its buffer can pay for, up to 36 stacks and never more than the trade has in stock.

2) A drone collects the payment. If it leaves without it, the payment goes back in the buffer and the Controller orders again.

3) A second drone delivers the goods into the output buffer, and the crafts count as done.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Pattern Encoding</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Open a Pattern Encoding Terminal, pick a trade in JEI's Amadron category and press **+**.
* Encoding turns it into an <ItemLink id="nep:amadron_pattern"/> naming that one offer.
* Only item-for-item trades encode. Trades that pay or deliver a fluid are skipped.
* Amadron's offers change over time. A pattern for an offer that is no longer listed stalls with **Offer gone**, so re-encode it against one that is.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">If Nothing Happens</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* **Offer gone.** Amadron no longer lists the trade.
* **Out of stock.** The trade has no stock left. The Controller orders again once Amadron restocks it.
* **Waiting on the drone.** The goods are a while late. Check the Controller stayed loaded.
* The Controller must be on a powered ME network, and it takes up <nep:ConfigValue name="pneumaticcraftControllerChannels"/> channels.

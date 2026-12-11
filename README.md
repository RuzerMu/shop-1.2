# GoldShop Plugin (Paper 26.2)

Custom GUI shop plugin (45-slot GUI, up to 10 items) + 3-row personal `/backpack` (27 storage slots + Back to Shop bar) with automatic **1 Gold Block = 9 Gold Ingots** conversion.

## Commands
- `/shop` — Open the Gold Shop GUI
- `/backpack` (or `/bp`) — Open your 3-row personal backpack
- `/shop add <name> <price>` — (OP) Hold an item in hand to add it to the shop (max 10 items)
- `/shop setprice <name> <new_price>` — (OP) Edit an item's price
- `/shop remove <name>` — (OP) Remove an item from the shop
- `/shop reload` — (OP) Reload `config.yml` and `backpacks.yml`

## Build
```bash
mvn -B package
```

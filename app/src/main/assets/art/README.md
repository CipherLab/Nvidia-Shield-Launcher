Own art per app, named by package (all optional; .jpg, .png or .webp):

    <package>.jpg           background, lightly blurred (1920 wide; heroes 1920x620 work well)
    <package>.capsule.jpg   tall tile, 2:3 (600x900)
    <package>.wide.jpg      the wide first tile, about 2:1 (920x430)

The images aren't in the repo. `tools/fetch-art.sh` downloads the current picks from
SteamGridDB (community uploads; see tools/art-picks.txt). Apps without art fall back to
their own banner.

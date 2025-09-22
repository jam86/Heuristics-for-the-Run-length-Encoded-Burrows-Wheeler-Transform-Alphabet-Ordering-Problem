#!/usr/bin/python3

import subprocess

dirs = [
	"cantrbry-seed",
	"cantrbry-insert-seed",
	"cantrbry-insert-then-swap-seed",
	"cantrbry-swap-then-insert-seed",
	"cantrbry-insert-then-swap-seed-rev",
	"cantrbry-insert-seed-rev",
	"cantrbry-swap-then-insert-seed-rev",
	"cantrbry-seed-rand",
	"cantrbry-seed-rand",
	"cantrbry-insert-seed-rand",
	"cantrbry-insert-then-swap-seed-rand",
	"cantrbry-swap-then-insert-seed-rand"
]
for dirname in dirs:
	subprocess.run(["/bin/bash", "./make_local_search_heatmap_data.sh", dirname])
subprocess.run(["/bin/bash", "./plot_local_search_heatmaps.sh"])

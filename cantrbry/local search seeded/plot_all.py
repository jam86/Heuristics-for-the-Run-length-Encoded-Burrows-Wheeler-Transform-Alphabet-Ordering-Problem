#!/usr/bin/python3

import subprocess

""""cantrbry-seed",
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
	"cantrbry-swap-then-insert-seed-rand",
	"cantrbry-seed-rev"
	"""

dirs = [
	"cantrbry-seed"
]
for dirname in dirs:
	subprocess.run(["/bin/bash", "./plot.sh", dirname])

subprocess.run(["/usr/bin/python3", "./plot_local_search_heatmap_data.py"])
subprocess.run(["/usr/bin/python3", "../../plotComparisonOverTimeLocalSearch.py", ".", "../data/cantrbry", "/dev/null", "./comparison/"])

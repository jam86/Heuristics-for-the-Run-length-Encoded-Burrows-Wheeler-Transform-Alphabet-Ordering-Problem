#!/bin/bash

mkdir -p combined_plots/
python3 ../../plotPointsFromLocalSearch.py . combined_plot_config.json combined_plots/ ../data/cantrbry

mkdir -p combined_plots/tables/
for i in combined_plots/stats/*; do
	if [ -d "$i" ]; then
		echo "" > "combined_plots/tables/$(basename ${i}).tex"
		for j in ${i}/*; do
			echo "${j}"
			python3 ../../make_table.py "${j}" formatting "make_table_formatting_config.json" "table_name" "stats-$(basename ${i})-$(basename ${j})" "table_caption" "Stats test for $(basename ${i}) on $(basename ${j})" >> "combined_plots/tables/$(basename ${i}).tex"
		done
	fi
done

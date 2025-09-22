#!/bin/bash

for j in ./compare_local_search_neighbour/*; do
	for i in "$j"/*; do
		if [ -f "$i" ]; then
			continue
		fi
		python3 ../../combine_json.py "$i" "${i}/../$(basename "${i}").json" nested
		python3 ../../make_heatmap.py "${i}/../$(basename "${i}").json" formatting "formatting_heatmap_rank_neighbour_methods.json" output "${i}/../$(basename "${i}").png"
	done
done

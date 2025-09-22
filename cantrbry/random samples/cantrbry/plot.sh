#!/bin/bash

mkdir -p plots
for x in *.dat.gz; do
	echo "$x"
	if [ -n "$1" ]; then
		name=$(basename $x)
		name=$(echo "$name" | sed "s/cantrbry.csv.gz-//")
		name=$(echo "$name" | sed "s/.dat.gz//")
		echo "$1/$name"
		python3 ../../../plotPointsFromRandomSamplesAndLocalSearchRaincloud.py "$x" "$1/$name" "../../../../data/cantrbry/cantrbry" "plots/combined-no-minima-$(basename ${x}).png" 0
		python3 ../../../plotPointsFromRandomSamplesAndLocalSearchRaincloud.py "$x" "$1/$name" "../../../../data/cantrbry/cantrbry" "plots/combined-$(basename ${x}).png" 1
		#echo $name
	else
		python3 ../../../plotPointsFromRandomSamplingLandscape.py "$x" "plots/" ../../data/cantrbry
		mkdir -p plots/time_to_better_than_random
		mkdir -p plots/starts_better_than_random
		mkdir -p plots/better_than_random_orderings
		mkdir -p plots/all_start_percentage_change
		python3 ../../../plotRandomSampleStepsAndLocalSearch.py "$x" "../../local search seeded" "../../local search seeded/combined_plot_config.json" "plots/time_to_better_than_random/${x}.png" "plots/time_to_better_than_random/${x}.json" ../../data/cantrbry "plots/starts_better_than_random/${x}.json" "plots/better_than_random_orderings/${x}.json" "plots/all_start_percentage_change/${x}.json"
	fi
done
python3 ../../../combine_json.py "plots/" stats.json
python3 ../../../combine_json.py "plots/percentage_diff/" percentage_diff.json
python3 ../../../combine_json.py "plots/percentage_diff_data/" percentage_diff_data.json
python3 ../../../combine_json.py "plots/normal/" normal.json
python3 ../../../combine_json.py "plots/time_to_better_than_random/" time_to_better_than_random.json
python3 ../../../swap_json_row_col.py time_to_better_than_random.json swapped_time_to_better_than_random.json
python3 ../../../combine_json.py "plots/starts_better_than_random/" starts_better_than_random.json
python3 ../../../combine_json.py "plots/better_than_random_orderings/" better_than_random_orderings.json
python3 ../../../combine_json.py "plots/all_start_percentage_change/" all_start_percentage_change.json
python3 ../../../make_heatmap.py all_start_percentage_change.json formatting "formatting_all_start_percentage_change.json" output all_start_percentage_change.png

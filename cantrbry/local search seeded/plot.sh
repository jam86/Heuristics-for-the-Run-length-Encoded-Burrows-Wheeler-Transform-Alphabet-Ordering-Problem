if [ -z "$1" ]; then
	echo "Missing argument"
	exit
fi

mkdir -p "$1/plots"
for i in $1/*; do
	if [[ $i == *.json ]]; then
		continue
	fi
	python3 ../../graphOverTimeFitness.py "$i" "../data/cantrbry" "$1/plots" "$(basename ${i})" "../random samples/cantrbry" c r
	python3 ../../combine_json.py "$(basename ${i})" "$1/stats.json"
	
	mkdir -p "$1/freq"
	python3 ../../plotFrequencyOfOrderingChangesPerPosition.py "$i" "$1/freq"
done

python3 ../../combine_json.py "$1/plots/step_stats" "$1/step_stats.json"
python3 ../../combine_json.py "$1/plots/local_minima_steps" "$1/local_minima_steps.json"
python3 ../../combine_json.py "$1/plots/percent_change_size_stats" "$1/percent_change_size_stats.json"
python3 ../../combine_json.py "$1/plots/min_vals" "$1/min_vals.json"
python3 ../../combine_json.py "$1/plots/min_vals_1000" "$1/min_vals_1000.json"
python3 ../../combine_json.py "$1/plots/min_vals_5000" "$1/min_vals_5000.json"
python3 ../../combine_json.py "$1/plots/min_vals_percent" "$1/min_vals_percent.json"
python3 ../../combine_json.py "$1/plots/min_vals_percent_1000" "$1/min_vals_1000_percent.json"
python3 ../../combine_json.py "$1/plots/min_vals_percent_5000" "$1/min_vals_5000_percent.json"
mkdir -p "$1/combine_min_vals"
cp "$1/min_vals_1000_percent.json" "$1/combine_min_vals"
cp "$1/min_vals_percent.json" "$1/combine_min_vals"
python3 ../../combine_json.py "$1/combine_min_vals" "$1/combined_min_vals.json" nested
python3 ../../combine_json.py "$1/plots/improvements_per_run" "$1/improvements_per_run.json"

mkdir -p "$1/vs plots"
python3 ../../plotTimeToMinima.py "$1" "../data/cantrbry" "$1/vs plots"

mkdir -p "$1/comparison_plots"
python3 ../../plotLocalSearchStartPositionComparisonsOverTime.py "$1" "../data/cantrbry" "../random samples/cantrbry" "$1/comparison_plots" r

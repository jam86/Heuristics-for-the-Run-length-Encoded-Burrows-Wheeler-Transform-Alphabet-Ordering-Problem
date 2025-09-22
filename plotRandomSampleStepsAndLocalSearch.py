#!/usr/bin/python3

import sys
import os
import gzip
import matplotlib.pyplot as plt
import ptitprince as pt
import numpy as np
import statistics
import json
from scipy import stats as scistats
import re
import math
import glob

if len(sys.argv) < 10:
	print("Usage: %s [random samples data.dat.gz] [all local search data directory] [config] [output plot file] [output stats file] [original data directory] [output better than random starts stats] [better than random orderings stats] [all start percentage change stats]" % (sys.argv[0]))
	exit()

def load_local_search_data_file(path):
	with open(path, "r") as f:
		ysDict = {}
		ys = []
		prevRun = ""
		prevValue = None
		times = []
		steps = []
		steps_to_local_minima = []
		countedSteps = 0
		for line in f:
			if line.startswith("Run"):
				if prevRun != "":
					ysDict[prevRun] = ys
				prevRun = line
				ys = []
				prevValue = None
				countedSteps = 0
			elif line.startswith("* "):
				ys += ([prevValue] * int(line[2:]))
				countedSteps += int(line[2:])
			elif line.startswith("Total "):
				match = re.match("Total ([0-9]+) steps, ([0-9]+)ns", line)
				step = int(match.group(1))
				steps.append(step)
				times.append(int(match.group(2)))
				steps_to_local_minima.append(countedSteps)
				# the end of each run will show as missing steps since we don't write the final neighbourhood search failures in each run
				#if step > countedSteps:
				#	print("Missing %d ending steps" % (step - countedSteps))
			else:
				match = re.match("\[(.*)\]: ([\d]+)", line)
				try:
					prevValue = int(match.group(2))
				except:
					break
				ys.append(prevValue)
				countedSteps += 1
		if prevRun != "":
			ysDict[prevRun] = ys
		
		avgSteps = np.mean(steps)
		avgTime = np.mean(times) / float(1e9) / 60
		avgTimePerSteps = []
		for i in range(len(steps)):
			avgTimePerSteps.append(times[i] / float(steps[i]))
		avgTimePerStep = np.mean(avgTimePerSteps) / float(1e6)
		if math.isnan(avgSteps) or math.isnan(avgTime) or math.isnan(avgTimePerStep):
			avgSteps = 0
			avgTime = 0
			avgTimePerStep = 0
		
		min_vals = []
		for _, vs in ysDict.items():
			min_vals.append(min(vs))
		#stats[sys.argv[1]] = make_stats(min_vals)
		#step_stats[sys.argv[1]] = make_stats(steps)
		#local_minima_steps_stats[sys.argv[1]] = make_stats(steps_to_local_minima)
		
		return ysDict

if __name__ == "__main__":
	for x in sys.argv[1:2]:
		if x.endswith(".json"):
			exit(1)
	
	fitness_random_samples = []
	with open(sys.argv[1], "rb") as f:
		with gzip.open(f, "rt") as gz: #, thread=os.cpu_count()) as gz:
			for line in gz:
				line = line.split('\0')
				#print(line)
				fitness_random_samples.append(int(line[0].replace(".0", "")))
	
	search_file = os.path.basename(sys.argv[1]).replace(".dat.gz", "").replace("cantrbry.csv.gz-", "")
	
	original_data_path = os.path.join(sys.argv[6], search_file)
	if os.path.exists(original_data_path):
		filesize = os.path.getsize(original_data_path)
	
	allowed_local_search_directories = []
	with open(sys.argv[3]) as f:
		config = json.load(f)
		allowed_local_search_directories = config["directories"] if "directories" in config.keys() else []
	print("Plotting for {}".format(allowed_local_search_directories))
	
	local_search_data = {}
	for dirname in glob.glob(os.path.join(sys.argv[2], "*")):
		if os.path.basename(dirname) in allowed_local_search_directories:
			if not os.path.isdir(dirname):
				print("Not a directory {}".format(dirname))
				continue
			
			fpath = os.path.join(dirname, search_file)
			if os.path.exists(fpath) and os.path.isfile(fpath):
				fitness_local_search = load_local_search_data_file(fpath)
				#fitness_local_search = fitness_local_search[list(fitness_local_search.keys())[0]]
				local_search_data[os.path.basename(dirname)] = fitness_local_search
			else:
				print("Missing data {}".format(fpath))
	
	plot_points_random = []
	plot_points_local_search = {}
	#collect_num = 10
	#prev_plot_index = None
	#best_random_sample = None
	#steps_to_better_than_random = {}
	#min_random_sample = min(fitness_random_samples)
	#for index, fitness_random in enumerate(fitness_random_samples):
	#	if best_random_sample is None or best_random_sample > fitness_random:
	#		best_random_sample = fitness_random
	#	
	#	if prev_plot_index is None or prev_plot_index + collect_num - 1 == index:
	#		plot_points_random.append(best_random_sample)
	#		
	#		for k, v in local_search_data.items():
	#			if k not in plot_points_local_search.keys():
	#				plot_points_local_search[k] = []
	#			
	#			fitness_local_search = local_search_data[k]
	#			if index < len(fitness_local_search):
	#				plot_points_local_search[k].append(fitness_local_search[index])
	#		prev_plot_index = index
	#	
	#	for k, _ in local_search_data.items():
	#		if len(local_search_data[k]) <= index:
	#			break
	#		if local_search_data[k][index] < min_random_sample:
	#			if k not in steps_to_better_than_random.keys():
	#				steps_to_better_than_random[k] = index
	#for k, _ in local_search_data.items():
	#	if k not in steps_to_better_than_random.keys():
	#		steps_to_better_than_random[k] = -1
	
	plot_points_random = []
	best_random_sample = None
	for sample in fitness_random_samples:
		if best_random_sample is None or sample < best_random_sample:
			best_random_sample = sample
		plot_points_random.append(best_random_sample)

	random_points_len = len(plot_points_random)
	print("{} random points".format(random_points_len))
	
	random_start_runs = []
	random_start_data = []
	for i in range(20):
		random_start_runs.append("Run " + str(i))
	all_start_percentage_change = {
		search_file: {}
	}
	better_than_random_starts = {}
	for dirname, experiment_data in local_search_data.items():
		experiment_better_than_random_starts = []
		for start_position, vs in experiment_data.items():
			start_val = vs[0]
			matches_random_runs = False
			for start in random_start_runs:
				if start_position.startswith(start):
					matches_random_runs = True
					break
			if matches_random_runs:
				random_start_data.append(start_val)
				continue
			split_pos = start_position.find(":")
			all_start_percentage_change[search_file][start_position[:split_pos].replace("Run ", "")] = (float(start_val) - filesize) / filesize * 100.0
			if start_val < best_random_sample:
				experiment_better_than_random_starts.append((
					start_val, start_position
				))
		if search_file not in better_than_random_starts.keys():
			better_than_random_starts[search_file] = {}
		better_than_random_starts[search_file][dirname] = {
			"best_random": best_random_sample,
			"starts": experiment_better_than_random_starts
		}
	all_start_percentage_change[search_file]["Best Random Start"] = (float(min(random_start_data)) - filesize) / filesize * 100.0
	all_start_percentage_change[search_file]["Best Random Sample"] = (float(best_random_sample) - filesize) / filesize * 100.0
	
	better_than_random_orderings = {}
	steps_to_better_than_random = {}
	for dirname, experiment_data in local_search_data.items():
		print(dirname, steps_to_better_than_random)
		better_than_random_step = None
		experiment_better_than_random_data = []
		better_than_random_orderings_experiment = []
		
		prev_min = None
		for i in range(random_points_len):
			vals = []
			for ordering_data, vs in experiment_data.items():
				if i >= len(vs):
					continue
				vals.append((vs[i], ordering_data))
			if len(vals) == 0:
				continue
			#val = min(vals)
			
			for val_data in vals:
				_val, val_ordering = val_data
				if val_ordering not in better_than_random_orderings_experiment and _val < best_random_sample:
					experiment_better_than_random_data.append({
						"step": i,
						"fitness": _val,
						"ordering": val_ordering
					})
					better_than_random_orderings_experiment.append(val_ordering)
			
			vals = sorted(vals)
			val = vals[0][0]
			if prev_min is None or val < prev_min:
				prev_min = val
			if val > prev_min:
				val = prev_min
			
			if dirname not in plot_points_local_search.keys():
				plot_points_local_search[dirname] = []
			plot_points_local_search[dirname].append((float(val) - filesize) / filesize * 100.0)
			
			if val < best_random_sample:
				if better_than_random_step is None:
					print("{},{} best random {}, achieved {} in {}".format(search_file, dirname, best_random_sample, val, i))
					better_than_random_step = i
		
		if search_file not in steps_to_better_than_random.keys():
			steps_to_better_than_random[search_file] = {}
			better_than_random_orderings[search_file] = {}
		steps_to_better_than_random[search_file][dirname] = better_than_random_step
		better_than_random_orderings[search_file][dirname] = {
			"best_random": best_random_sample,
			"starts": experiment_better_than_random_data
		}
	
	plt.plot(range(len(plot_points_random)), [(float(x) - filesize) / filesize * 100.0 for x in plot_points_random], label="Random", linestyle="dashed")
	"""label_mapping = {
		"cantrbry-insert-seed": "Insert only",
		"cantrbry-insert-seed-rand": "Insert random neighbours",
		"cantrbry-insert-seed-rev": "Insert reverse neighbours",
		"cantrbry-insert-then-swap-seed": "Insert then swap",
		"cantrbry-insert-then-swap-seed-rand": "Insert then swap, random neighbours",
		"cantrbry-insert-then-swap-seed-rev": "Insert then swap, reverse neighbours",
		"cantrbry-seed": "Swap only",
		"cantrbry-seed-rand": "Swap random neighbours",
		"cantrbry-seed-rev": "Swap only, reverse neighbours",
		"cantrbry-swap-then-insert-seed": "Swap then insert",
		"cantrbry-swap-then-insert-seed-rand": "Swap then insert, random neighbours",
		"cantrbry-swap-then-insert-seed-rev": "Swap then insert, reverse neighbours",
	}"""
	label_mapping = {
		"cantrbry-insert-seed": "I, Lex",
		"cantrbry-insert-seed-rand": "I, Random",
		"cantrbry-insert-seed-rev": "I, RevLex",
		
		"cantrbry-insert-then-swap-seed": "ItS, Lex",
		"cantrbry-insert-then-swap-seed-rand": "ItS, Random",
		"cantrbry-insert-then-swap-seed-rev": "ItS, RevLex",
		
		"cantrbry-seed": "S, Lex",
		"cantrbry-seed-rand": "S, Random",
		"cantrbry-seed-rev": "S, RevLex",
		
		"cantrbry-swap-then-insert-seed": "StI, Lex",
		"cantrbry-swap-then-insert-seed-rand": "StI, Random",
		"cantrbry-swap-then-insert-seed-rev": "StI, RevLex"
	}
	print(plot_points_local_search.keys())
	line_num = 1
	col_repeat_len = 10
	styles = ["solid", "dotted"]
	current_style = None
	current_style_index = -1
	for k, v in plot_points_local_search.items():
		if current_style is None or line_num == col_repeat_len - 1:
			line_num = 1
			current_style_index += 1
			current_style = styles[current_style_index]
			if current_style_index > len(styles) - 1:
				current_style_index = 0
				print("Wrapped around line style list")
		plt.plot(range(len(v)), v, label=label_mapping[k], linestyle=current_style)
		line_num += 1
	plt.legend(loc=1, fontsize="small")
	plt.title(search_file, fontsize=12)
	plt.xlabel("Steps (neighbour evaluations or random sample)", fontsize=12)
	plt.ylabel("Percentage change", fontsize=12)
	plt.tight_layout()
	plt.savefig(sys.argv[4], dpi=300)
	
	"""
	need stats for the time steps taken for reaching a fitness which is
	smaller than the random samples, so first instance step that is
	better than random
	"""
	stats = steps_to_better_than_random
	with open(sys.argv[5], "w") as f:
		json.dump(stats, f)
	
	stats = better_than_random_starts
	with open(sys.argv[7], "w") as f:
		json.dump(stats, f)
		
	stats = better_than_random_orderings
	with open(sys.argv[8], "w") as f:
		json.dump(stats, f)
	
	stats = all_start_percentage_change
	with open(sys.argv[9], "w") as f:
		json.dump(stats, f)

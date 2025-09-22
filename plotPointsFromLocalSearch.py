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
import itertools
import seaborn as sns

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
		try:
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
		except UnicodeDecodeError as e:
			print(path)
			raise e
		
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
			try:
				min_vals.append(vs[-1])
			except:
				print("Missing data for {}".format(path))
		#stats[sys.argv[1]] = make_stats(min_vals)
		#step_stats[sys.argv[1]] = make_stats(steps)
		#local_minima_steps_stats[sys.argv[1]] = make_stats(steps_to_local_minima)
		
		return min_vals, steps, steps_to_local_minima


def remove_symmetric(xs):
    new_xs_indexes = []
    for i, (a, b) in enumerate(xs):
        if (b, a) in xs:
            j = xs.index((b, a))
            if j in new_xs_indexes:
                continue
        new_xs_indexes.append(i)

    return [x for i, x in enumerate(xs) if i in new_xs_indexes]


def make_paired_stats(data):
	stats = {}
	for fname in data.keys():
		stats[fname] = {}
		
		for a, b in remove_symmetric(list(itertools.combinations(data[fname].keys(), r=2))):
			data_a = data[fname][a]
			data_b = data[fname][b]
			len_a = len(data_a)
			len_b = len(data_b)
			if len_a == 0 or len_b == 0:
				continue
			if len_a != len_b:
				print("Unequal lengths for {} type {}, {} ({}, {})".format(fname, a, b, len_a, len_b))
				continue
			
			if a not in stats[fname].keys():
				stats[fname][a] = {}
			stats[fname][a][b] = {
				"shapiro_a": scistats.shapiro(data_a),
				"shapiro_b": scistats.shapiro(data_b),
				"paired_t": scistats.ttest_rel(data_a, data_b),
				"wilcoxon": scistats.wilcoxon(data_a, data_b),
				"ks_2sample": scistats.ks_2samp(data_a, data_b),
				"mannwhitneyu": scistats.mannwhitneyu(data_a, data_b),
				"wilcoxon_greater": scistats.wilcoxon(data_a, data_b, alternative="greater"),
				"wilcoxon_less": scistats.wilcoxon(data_a, data_b, alternative="less"),
				"mannwhitneyu_greater": scistats.mannwhitneyu(data_a, data_b, alternative="greater"),
				"mannwhitneyu_less": scistats.mannwhitneyu(data_a, data_b, alternative="less"),
			}
	return stats


def unique(xs):
	us = []
	for x in xs:
		if x not in us:
			us.append(x)
	return us


def make_stats(fitness_vals):
	return {
		"mean": np.mean(fitness_vals),
		"std": np.std(fitness_vals),
		"median div": scistats.median_abs_deviation(fitness_vals, scale="normal"),
		"max": max(fitness_vals),
		"min": min(fitness_vals),
		"median": statistics.median(fitness_vals),
		"mode": statistics.mode(fitness_vals)
	}


if __name__ == "__main__":
	if len(sys.argv) < 5:
		print("Usage: %s [local search data directory] [plot directory config] [plot file directory output] [original data dir] [options]" % (sys.argv[0]))
		exit(1)
	
	options = {
		"no_outliers": False
	}
	if len(sys.argv) > 5:
		for option in sys.argv[5:]:
			option = option.lower()
			if option in options.keys():
				options[option] = True
			else:
				raise Exception("Unknown option {}".format(option))
	outliers = not options["no_outliers"]
	
	with open(sys.argv[2]) as f:
		plot_config = json.load(f)
	allowed_plot_directories = plot_config["directories"] if "directories" in plot_config else []
	print("Plotting for: {}".format(', '.join(['"{}"'.format(x) for x in allowed_plot_directories])))
	
	additional_stats_groups = plot_config["additional_stats_groups"] if "additional_stats_groups" in plot_config else {}
	
	method_rename = {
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
	
	data_per_file = {}
	data_steps_per_file = {}
	dirs = glob.glob(os.path.join(sys.argv[1], "*"))
	min_values_per_file = {}
	data_steps_for_method_for_file = {}
	for dir_path in sorted([x for x in dirs if os.path.isdir(x) and os.path.basename(x) in allowed_plot_directories]):
		if not os.path.isdir(dir_path) or os.path.basename(dir_path) not in allowed_plot_directories:
			continue
		files = glob.glob(os.path.join(dir_path, "*"))
		for path in files:
			if os.path.isdir(path) or path.endswith(".json"):
				continue
			
			values, _, steps_until_minima = load_local_search_data_file(path)
			
			filesize = os.path.getsize(os.path.join(sys.argv[4], os.path.basename(path)))
			
			fname = os.path.basename(path)
			if fname not in data_per_file:
				data_per_file[fname] = {
					"chart": [],
					"fitness": [],
					"type": []
				}
				data_steps_per_file[fname] = {
					"chart": [],
					"fitness": [],
					"type": []
				}
				min_values_per_file[fname] = {}
			
			method = os.path.basename(dir_path)
			if method in method_rename.keys():
				method = method_rename[method]
			data_per_file[fname]["chart"].extend([method] * len(values))
			data_per_file[fname]["fitness"].extend([(float(x) - filesize) / filesize * 100.0 for x in values])
			
			#data_per_file[fname]["type"].extend([method] * len(values))
			
			data_steps_per_file[fname]["chart"].extend([method] * len(steps_until_minima))
			data_steps_per_file[fname]["fitness"].extend(steps_until_minima)
			#data_steps_per_file[fname]["type"].extend([os.path.basename(dir_path)] * len(steps_until_proven_local_minima))
			
			min_values_per_file[fname][os.path.basename(dir_path)] = values
			
			method = os.path.basename(dir_path)
			if method not in data_steps_for_method_for_file.keys():
				data_steps_for_method_for_file[method] = {}
			data_steps_for_method_for_file[method][fname] = max(steps_until_minima)
	
	with open(os.path.join(sys.argv[3], "steps.json"), "w") as f:
		f.write(json.dumps(data_steps_for_method_for_file, sort_keys=True, indent=4))
	
	for fname, formatted in data_per_file.items():
		if len(formatted["chart"]) == 0:
			print("No plot data for {}".format(fname))
			continue
		plt.clf()
		plt.figure(figsize=(10, 8), dpi=300)
		ax = plt.gca()
		
		#chart = pt.RainCloud(x = xdata, y = ydata, hue = "type" if len(unique(formatted["type"])) > 1 else None, data = formatted, ax = ax, box_showfliers=outliers, width_viol = 0, alpha = .65, dodge = True, pointplot = False, move = .2, orient=orient)
		chart = sns.boxplot(data = formatted, x = "chart", y = "fitness", hue = None, ax = ax)
		#chart.set_xticklabels(chart.get_xticklabels(), rotation=90)
		#plt.xlabel("Text")#, fontsize=35)
		
		plt.title(os.path.basename(fname), fontsize=22)
		plt.xlabel("Method", fontsize=22)
		plt.ylabel("Percentage change", fontsize=22)
		plt.xticks(rotation=45)
		
		#plt.title("Fitness spread per method for local search")
		plt.tight_layout()
		
		plt.savefig(os.path.join(sys.argv[3], "fitness." + fname + ".png"))
		plt.close()

	try:
		#TODO: catch inside function instead
		stats = make_paired_stats(min_values_per_file)
	except:
		stats = {}
	data_per_file_per_stat = {}
	for fname, stats_per_file_data in stats.items():
		for cmp_a, cmp_a_data in stats_per_file_data.items():
			for cmp_b, cmp_b_data in cmp_a_data.items():
				print(cmp_a, cmp_b)
				for stat_name, stat_data in cmp_b_data.items():
					if fname not in data_per_file_per_stat.keys():
						data_per_file_per_stat[fname] = {}
					if stat_name not in data_per_file_per_stat[fname].keys():
						data_per_file_per_stat[fname][stat_name] = {}
					if cmp_a not in data_per_file_per_stat[fname][stat_name].keys():
						data_per_file_per_stat[fname][stat_name][cmp_a] = {}
					data_per_file_per_stat[fname][stat_name][cmp_a][cmp_b] = stat_data[1]
					print(data_per_file_per_stat[fname][stat_name][cmp_a])
	for fname, stats_per_file_data in data_per_file_per_stat.items():
		for stat_name, stat_data in stats_per_file_data.items():
			try:
				os.mkdir(os.path.join(sys.argv[3], "stats"))
			except FileExistsError:
				pass
			out_path = os.path.join(sys.argv[3], "stats", stat_name)
			try:
				os.mkdir(out_path)
			except FileExistsError:
				pass
			
			with open(os.path.join(out_path, fname + "_fitness.json"), "w") as f:
				f.write(json.dumps(stat_data, sort_keys=True, indent=4))
	
	stats = {}
	for fname, formatted in data_steps_per_file.items():
		if len(formatted["chart"]) == 0:
			print("No plot data for {}".format(fname))
			continue
		plt.clf()
		plt.figure(figsize=(10, 8), dpi=300)
		ax = plt.gca()
		
		#chart = pt.RainCloud(x = xdata, y = ydata, hue = "type" if len(unique(formatted["type"])) > 1 else None, data = formatted, ax = ax, box_showfliers=outliers, width_viol = 0, alpha = .65, dodge = True, pointplot = False, move = .2, orient=orient)
		chart = sns.boxplot(data = formatted, x = "chart", y = "fitness", hue = None, ax = ax)
		#chart.set_xticklabels(chart.get_xticklabels(), rotation=90)
		#plt.xlabel("Text")#, fontsize=35)
		
		plt.title(os.path.basename(fname), fontsize=22)
		plt.ylabel("Steps to local minima", fontsize=22)
		plt.xlabel("Method", fontsize=22)
		plt.xticks(rotation=45, fontsize=14)
		
		#plt.title("Steps to proven local minima spread per method for local search")
		plt.tight_layout()
		
		plt.savefig(os.path.join(sys.argv[3], "steps." + fname + ".png"))
		plt.close()
		
		#stats = {**stats, **make_stats(formatted)}

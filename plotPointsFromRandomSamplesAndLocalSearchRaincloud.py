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
import seaborn as sns

if len(sys.argv) < 6:
	print("Usage: %s [random samples data.dat.gz] [local search data file] [original data directory] [plot file] [plot local minima? 0/1]" % (sys.argv[0]))
	exit()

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
		max_vals = []
		for _, vs in ysDict.items():
			min_vals.append(vs[-1])
			max_vals.append(vs[0])
		#stats[sys.argv[1]] = make_stats(min_vals)
		#step_stats[sys.argv[1]] = make_stats(steps)
		#local_minima_steps_stats[sys.argv[1]] = make_stats(steps_to_local_minima)
		
		roman_alphabet_key = None
		for k in ysDict.keys():
			if k.startswith("Run Roman alphabet"):
				roman_alphabet_key = k
		
		if roman_alphabet_key is not None:
			rom_vals = [ysDict[roman_alphabet_key][0]]
		else:
			rom_vals = [0]
			print("Missing roman alphabet run")
			print(ysDict.keys())
		
		return min_vals, max_vals, rom_vals

if __name__ == "__main__":
	formatted = {
		"chart": [],
		"fitness": [],
		"type": []
	}
	
	for x in sys.argv[1:2]:
		if x.endswith(".json"):
			exit(1)
	
	plot_local_minima = sys.argv[5] == "1"
	colours = sns.color_palette("Set2")[0:2]
	
	try:
		min_vals, max_vals, rom_vals = load_local_search_data_file(sys.argv[2])
	except FileNotFoundError:
		print("Missing data for {}".format(sys.argv[2]))
		exit(1)
	
	if plot_local_minima:
		for val in max_vals:
			formatted["fitness"].append(int(val))
			formatted["chart"].append(0)
			formatted["type"].append("Local Search Start")
	
	with open(sys.argv[1], "rb") as f:
		with gzip.open(f, "rt") as gz: #, thread=os.cpu_count()) as gz:
			for line in gz:
				line = line.split('\0')
				#print(line)
				formatted["fitness"].append(int(line[0].replace(".0", "")))
				formatted["chart"].append(0)
				formatted["type"].append("Random Samples")
	num_random = len(formatted["fitness"])
	#num_local_search = len(formatted["fitness"]) - num_random
	
	if plot_local_minima:
		for val in min_vals:
			formatted["fitness"].append(int(val))
			formatted["chart"].append(0)
			formatted["type"].append("Local Search Minima")
	
	outliers = True

	original_data_path = os.path.join(sys.argv[3], sys.argv[1].replace("cantrbry.csv.gz-", "").replace(".dat.gz", ""))
	filesize = os.path.getsize(original_data_path)
	formatted["fitness"] = [(float(x) - filesize) / filesize * 100.0 for x in formatted["fitness"]]
	
	plt.figure(figsize=(8, 6), dpi=300)
	ax = plt.gca()
	chart = pt.RainCloud(x = "chart", y = "fitness", hue = "type", hue_order = ["Random Samples", "Local Search Minima", "Local Search Start"], data = formatted, ax = ax, box_showfliers=outliers, width_viol = .5 , alpha = .65, dodge = True, pointplot = False, move = .2)
	
	rom_percent_diff = (float(rom_vals[0]) - filesize) / filesize * 100.0
	chart.plot([-50, 50], [rom_percent_diff, rom_percent_diff])
	
	#for val in rom_vals:
	#	formatted["fitness"].append(int(val))
	#	formatted["chart"].append(0)
	#	formatted["type"].append("Roman Alphabet")
	
	#chart.set_xticklabels(chart.get_xticklabels(), rotation=90)
	chart.set_xticklabels([""] * len(chart.get_xticklabels()))
	#plt.xlabel("Text length"), fontsize=35)
	plt.ylabel("Percentage change in file size", fontsize=16)#, fontsize=35)
	#plt.title("Random sample full text BWT RLE spread for\n%s, %d samples" % (sys.argv[1], num_random))
	#plt.title("Random samples vs local search for %s" % (os.path.basename(sys.argv[2])))
	plt.title(os.path.basename(sys.argv[2]), fontsize=16)
	
	ax.get_legend().remove()
	plt.tight_layout()
	plt.savefig(sys.argv[4])
	plt.close()

	stats = {
		sys.argv[2]: make_stats(formatted["fitness"])
	}
	with open(sys.argv[2] + ".json", "w") as f:
		f.write(json.dumps(stats, sort_keys=True, indent=4))

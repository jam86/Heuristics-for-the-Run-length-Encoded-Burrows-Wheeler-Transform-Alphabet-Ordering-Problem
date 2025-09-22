#!/usr/bin/python3

import sys
import os
import gzip
import matplotlib.pyplot as plt
import numpy as np
import statistics
import json
from scipy import stats as scistats
import re
import math
import glob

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
		
		return steps_to_local_minima, steps, min_vals

def calculate_alphabet_size(path):
	with open(path, "rb") as f:
		alphabet = []
		while (byte := f.read(1)):
			if byte not in alphabet:
				alphabet.append(byte)
		return len(alphabet)

if __name__ == "__main__":
	if len(sys.argv) < 4:
		print("Usage: %s [local search data directory] [original data directory] [plot file directory output] [options]" % (sys.argv[0]))
		exit(1)
	
	options = {
		"l": False
	}
	if len(sys.argv) > 4:
		for option in sys.argv[4:]:
			option = option.lower()
			if option in options.keys():
				options[option] = True
			else:
				raise Exception("Unknown option {}".format(option))
	
	files = glob.glob(os.path.join(sys.argv[1], "*"))
	all_steps_to_local_minima = []
	all_steps_to_proven_local_minima = []
	all_filesizes = []
	file_id = 0
	all_file_ids = []
	all_alphabet_sizes = []
	for path in files:
		if os.path.isdir(path) or path.endswith(".json"):
			continue
		steps_to_local_minima, steps, min_vals = load_local_search_data_file(path)
		fname = os.path.basename(path)
		original_data_path = os.path.join(sys.argv[2], fname)
		if os.path.exists(original_data_path):
			filesize = os.path.getsize(original_data_path)
			alphabet_size = calculate_alphabet_size(original_data_path)
		else:
			print("No original data for {}".format(fname))
			continue
		if len(steps_to_local_minima) == 0:
			print("No steps recorded for {}".format(path))
		all_steps_to_local_minima.extend(steps_to_local_minima)
		all_steps_to_proven_local_minima.extend(steps)
		all_filesizes.extend([filesize] * len(steps))
		all_file_ids.extend([file_id] * len(steps))
		file_id += 1
		all_alphabet_sizes.extend([alphabet_size] * len(steps))
	
	# steps vs proven steps
	#plt.clf()
	#plt.xlabel("steps to proven local minima")
	#plt.ylabel("steps to local minima")
	#plt.plot(all_steps_to_proven_local_minima, all_steps_to_local_minima)
	#plt.show()
	
	# alphabet size vs local minima steps
	plt.clf()
	plt.xlabel("alphabet size")
	plt.ylabel("steps to proven local minima")
	plt.scatter(all_alphabet_sizes, all_steps_to_proven_local_minima, c=all_file_ids)
	plt.savefig(os.path.join(sys.argv[3], "alphabet-vs-proven-local-min"))
	
	# file size vs percentage diff local minima vs proven local minima
	plt.clf()
	plt.xlabel("file size")
	plt.ylabel("percent change local minima steps to proven local minima steps")
	percent_change_steps = []
	for i, x in enumerate(all_steps_to_local_minima):
		percent_change_steps.append((float(x) - all_steps_to_proven_local_minima[i]) / all_steps_to_proven_local_minima[i] * 100.0)
	plt.scatter(all_filesizes, percent_change_steps, c=all_file_ids)
	plt.savefig(os.path.join(sys.argv[3], "filesize-vs-diff-min-proven-min"))
	
	# alphabet size vs percentage diff local minima vs proven local minima
	plt.clf()
	plt.xlabel("alphabet size")
	plt.ylabel("percent change local minima steps to proven local minima steps")
	plt.scatter(all_alphabet_sizes, percent_change_steps, c=all_file_ids)
	plt.savefig(os.path.join(sys.argv[3], "alphabet-vs-diff-min-proven-min"))
	
	# file size vs proven minima steps
	plt.clf()
	plt.xlabel("file size")
	plt.ylabel("steps to proven local minima")
	plt.scatter(all_filesizes, all_steps_to_proven_local_minima, c=all_file_ids)
	plt.savefig(os.path.join(sys.argv[3], "filesize-vs-proven-local-min"))
	
	# file size vs local minima steps
	plt.clf()
	plt.xlabel("file size")
	plt.ylabel("steps to local minima")
	plt.scatter(all_filesizes, all_steps_to_local_minima, c=all_file_ids)
	plt.savefig(os.path.join(sys.argv[3], "filesize-vs-local-min"))


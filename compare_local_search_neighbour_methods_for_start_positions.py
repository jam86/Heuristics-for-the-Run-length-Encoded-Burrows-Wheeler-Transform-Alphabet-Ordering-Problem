#!/bin/python3

import sys
import os
import json
import glob
import re
import numpy as np
import math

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
		
		#stats[sys.argv[1]] = make_stats(min_vals)
		#step_stats[sys.argv[1]] = make_stats(steps)
		#local_minima_steps_stats[sys.argv[1]] = make_stats(steps_to_local_minima)
		
		return steps_to_local_minima, steps, ysDict


if __name__ == "__main__":
	if len(sys.argv) < 4:
		print("Usage: %s [local search data directory] [original data directory] [output data dir]" % (sys.argv[0]))
		exit(1)
	
	step_limit_data = {
		"all": None,
		"1000": 1000,
		"5000": 5000
	}
	
	for set_name, set_limit in step_limit_data.items():
		data = {}
		step_data = {}
		neighbour_method = os.path.basename(sys.argv[1])
		files = glob.glob(os.path.join(sys.argv[1], "*"))
		random_names = []
		for i in range(20):
			random_names.append("Run " + str(i))
		for path in files:
			disallowed_types = [
				".json",
				".png",
				".eps",
			]
			path_is_disallowed = False
			for disallowed_type in disallowed_types:
				path_is_disallowed = path.endswith(disallowed_type)
				if path_is_disallowed:
					break
			if os.path.isdir(path) or path_is_disallowed:
				continue
			steps_to_local_minima, _, ysDict = load_local_search_data_file(path)
			
			fname = os.path.basename(path)
			original_data_path = os.path.join(sys.argv[2], fname)
			if os.path.exists(original_data_path):
				filesize = os.path.getsize(original_data_path)
			else:
				print("No original data for {}".format(fname))
				continue
			
			randoms = []
			for index, dict_vals in enumerate(ysDict.items()):
				k, vals = dict_vals
				if set_limit is not None:
					vals = vals[:set_limit]
				
				is_random = False
				for name in random_names:
					is_random = k.startswith(name)
					if is_random:
						break
				if not is_random:
					k = k[:k.find(":")].replace("Run ", "")
				else:
					randoms.append(vals[-1])
					continue
				
				v = vals[-1]
				if k not in data.keys():
					data[k] = {}
					step_data[k] = {}
				if fname not in data[k].keys():
					data[k][fname] = {}
					step_data[k][fname] = {}
				data[k][fname][neighbour_method] = (float(v) - filesize) / float(filesize) * 100.0
				step_data[k][fname][neighbour_method] = steps_to_local_minima[index]
			
			if len(randoms) > 0:
				v = min(randoms)
				k = "Best random start"
				if k not in data.keys():
					data[k] = {}
				if fname not in data[k].keys():
					data[k][fname] = {}
				data[k][fname][neighbour_method] = (float(v) - filesize) / float(filesize) * 100.0
		
		output_sets = {
			set_name: data
		}
		if set_limit is None:
			output_sets["{}_steps".format(set_name)] = step_data
		for set_dirname, set_data in output_sets.items():
			outdir = os.path.join(sys.argv[3], "compare_local_search_neighbour", set_dirname)
			try:
				os.makedirs(outdir)
			except FileExistsError:
				pass
			
			for start_pos, ds in set_data.items():
				pos_outdir = os.path.join(outdir, start_pos)
				try:
					os.mkdir(pos_outdir)
				except FileExistsError:
					pass
					
				with open(os.path.join(pos_outdir, "{}.json".format(neighbour_method)), "w") as f:
					json.dump(ds, f, indent=4)

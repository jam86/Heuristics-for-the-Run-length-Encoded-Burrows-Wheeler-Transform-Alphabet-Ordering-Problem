#!/usr/bin/python3

import os
import sys
import matplotlib.pyplot as plt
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
		
		
		"""min_vals_over_time = []
		max_val_len = None
		val_lens = []
		for _, ys in ysDict.items():
			val_lens.append(len(ys))
		max_val_len = max(val_lens)
		min_seen_value = None
		for i in range(max_val_len):
			vals = []
			for _, ys in ysDict.items():
				if i < len(ys):
					vals.append(ys[i])
			min_val = min(vals)
			if min_seen_value is None or min_val < min_seen_value:
				min_seen_value = min_val
			min_vals_over_time.append(min_seen_value)"""
			
		
		min_vals_over_time = []
		min_val = None
		min_k = None
		for k, ys in ysDict.items():
			if min_val is None or min_val > ys[-1]:
				min_val = ys[-1]
				min_vals_over_time = ys
				min_k = k
		
		return min_vals_over_time, min_k

def plot(data):
	styles = {
		#"cantrbry-seed": "solid",
		#"cantrbry-insert-seed": "solid",
		"cantrbry-insert-then-swap-seed": "dashed",
		"cantrbry-swap-then-insert-seed": "dashed"
	}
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
	
	random_start_names = []
	for i in range(20):
		random_start_names.append("Run " + str(i))
	
	method_name_mapping = {
		"FDA start": "FDA",
		"First": "First appearance",
		"Least": "Least freq first",
		"Most": "Most freq first",
		"Vowel": "Vowels First",
		"Roman alphabet": "ASCII Alphabet",
		"ChapinTate": "Chapin Tate",
		"InverseChapinTate": "Inverse Permutation Chapin Tate"
	}
	
	for fname, ds in data.items():
		plt.clf()
		for k, vs in ds.items():
			vs, new_k = vs
			
			starts_with_random = False
			for name in random_start_names:
				if new_k.startswith(name):
					starts_with_random = True
					break
			if starts_with_random:
				new_k = "Random initialization"
			else:
				pos = new_k.find(":")
				new_k = new_k[:pos]
				new_k = new_k.replace("Run ", "")
			if new_k in method_name_mapping.keys():
				new_k = method_name_mapping[new_k]
			
			plt.plot(vs, label="{} ({})".format(label_mapping[k], new_k), linestyle=styles[k] if k in styles else "solid")
		
		# plt.xlabel("Comparison of the best ordering over time")
		plt.ylabel("Percentage change", fontsize=16)
		plt.xlabel("Steps (function evaluations)", fontsize=16)
		#Local search method comparison for 
		plt.title("{}".format(fname), fontsize=16)
		plt.legend()
		
		ax = plt.gca()
		ax.ticklabel_format(style='plain')
		
		plt.tight_layout()
		plt.savefig(os.path.join(sys.argv[4], "{}.png".format(fname)))
		plt.close()


if __name__ == "__main__":
	if len(sys.argv) < 5:
		print("Usage: %s [local search data directory] [original data directory] [random sample dir] [output base dir]" % (sys.argv[0]))
		exit()
	
	comparing_dirs = [
		"cantrbry-seed",
		"cantrbry-insert-seed",
		"cantrbry-insert-then-swap-seed",
		"cantrbry-swap-then-insert-seed",
		"cantrbry-insert-then-swap-seed-rev",
		"cantrbry-insert-seed-rev",
		"cantrbry-swap-then-insert-seed-rev",
		"cantrbry-seed-rand",
		"cantrbry-seed-rev",
		"cantrbry-insert-seed-rand",
		"cantrbry-insert-then-swap-seed-rand",
		"cantrbry-swap-then-insert-seed-rand"
	]
	
	original_data_list = [os.path.basename(x) for x in glob.glob(os.path.join(sys.argv[2], "*")) if os.path.isfile(x) and not x.endswith(".json")]
	
	data = {}
	dirs = glob.glob(os.path.join(sys.argv[1], "*"))
	for dirpath in dirs:
		if not os.path.isdir(dirpath):
			continue
		basedirname = os.path.basename(dirpath)
		if basedirname not in comparing_dirs:
			continue
		
		for original_data_file in original_data_list:
			fpath = os.path.join(dirpath, original_data_file)
			if not os.path.exists(fpath):
				print("Missing {} in {}".format(original_data_file, dirpath))
				continue
			min_vals, method = load_local_search_data_file(fpath)
			filesize = os.path.getsize(os.path.join(sys.argv[2], original_data_file))
			
			if original_data_file not in data.keys():
				data[original_data_file] = {}
			data[original_data_file][basedirname] = ([(float(x) - filesize) / filesize * 100.0 for x in min_vals], method)
	
	plot(data)

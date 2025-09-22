#!/usr/bin/python3

import sys
import matplotlib.pyplot as plt
import seaborn as sns
import numpy as np
import os
import re
import math
import collections


def ordering_from_text(ordering_text):
	return re.findall("(?:(0x..|.)(?:, )?)+?", ordering_text)


def _load_local_search_data_file(f):
	ysDict = {}
	orderingsPerRun = {}
	ys = []
	orderings = []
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
				orderingsPerRun[prevRun] = orderings
				orderings = []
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
		# if step > countedSteps:
		#	print("Missing %d ending steps" % (step - countedSteps))
		elif line.startswith("# "):
			continue
			# match = re.match("\[(.*)\]: ([\d]+)", line[2:])
			# orderings.append((True, ordering_from_text(match.group(1))))
		else:
			match = re.match("\[(.*)\]: ([\d]+)", line)
			orderings.append((False, ordering_from_text(match.group(1))))
			try:
				prevValue = int(match.group(2))
			except:
				break
			ys.append(prevValue)
			countedSteps += 1
	if prevRun != "":
		ysDict[prevRun] = ys
		orderingsPerRun[prevRun] = orderings

	min_vals = []
	for i, vs in ysDict.items():
		min_vals.append((orderingsPerRun[i][-1][1], vs[-1]))

	return min_vals


def plot(temp_data):
	# rows are positions, cols are chars
	data = []
	cols = {}
	all_chars = []
	#worst_average = 0
	num_positions = len(temp_data.keys())
	for pos, v1 in temp_data.items():
		for char, fitnesses in v1.items():
			if char not in all_chars:
				all_chars.append(char)
			#fitness_average = np.mean(fitnesses)
			#if fitness_average > worst_average:
			#	worst_average = fitness_average
	maxFitness = 0
	minFitness = None
	for pos, v1 in temp_data.items():
		found_chars = []
		for char, fitnesses in v1.items():
			if char not in found_chars:
				found_chars.append(char)
			fitness_average = np.mean(fitnesses)
			for fitness in fitnesses:
				if fitness > maxFitness:
					maxFitness = fitness
				if minFitness is None or fitness < minFitness:
					minFitness = fitness
			if char not in cols.keys():
				cols[char] = []
			cols[char].append(fitness_average)
		# not every char is in every position
		for char in all_chars:
			if char not in found_chars:
				if char not in cols.keys():
					cols[char] = []
				cols[char].append(np.nan)
	# we need each col to appear in the same order in all plots
	orderedCols = collections.OrderedDict(sorted(cols.items()))
	all_chars = sorted(all_chars)
	# need to swap around the rows and cols for plotting
	# every row of the plot is for a single position across all chars
	# so arrange in rows of positions with cols as chars
	for pos in range(num_positions):
		data.append([])
		for char, avgs in orderedCols.items():
			data[pos].append(avgs[pos])
	plt.figure(figsize=(28,21))
	cmap = sns.cubehelix_palette(as_cmap=True, light=.9)
	#cmap.set_under(".5")
	mask = data == np.nan
	all_chars_labels = []
	for char in all_chars:
		if char == " " or char == '\t' or char == "\n":
			all_chars_labels.append(r"\x{0:02x}".format(ord(char)))
		else:
			all_chars_labels.append(char)
	print(minFitness, maxFitness)
	sns.heatmap(data, xticklabels=all_chars_labels, cmap=cmap, mask=mask, vmin=round(minFitness, -2), vmax=round(maxFitness, -2))
	plt.ylabel("Alphabet Position")
	plt.xlabel("Character")
	plt.savefig(sys.argv[2])


if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [data.dat.gz] [plot file]" % (sys.argv[0]))
		exit()

	temp_data = {}  # by position -> char -> fitness
	with open(sys.argv[1]) as f:
		min_vals = _load_local_search_data_file(f)
		for result in min_vals:
			ordering, fitness = result
			for index, char in enumerate(ordering):
				if index not in temp_data.keys():
					temp_data[index] = {}
				if char not in temp_data[index].keys():
					temp_data[index][char] = 0
				temp_data[index][char] += 1

		plot(temp_data)

#!/usr/bin/python3

import sys
import csv
import matplotlib.pyplot as plt
import seaborn as sns
import mgzip
import numpy as np
import re
import gc
from multiprocessing import Pool as ThreadPool
import os
import collections

if len(sys.argv) < 3:
	print("Usage: %s [data.dat.gz] [plot file]" % (sys.argv[0]))
	exit()

def process(match):
	processed_data = {}
	
	# fitness, ordering, factor lengths
	pos = 0
	for char in match[1].split(", "):
		if pos not in processed_data.keys():
			processed_data[pos] = {}
		processed_data[pos][char] = float(match[0])
		#np.std([int(x) for x in match[2].split(", ")])
		pos += 1
	
	return processed_data

temp_data = {} # by position -> char -> fitness
with open(sys.argv[1], "rb") as f:
	with mgzip.open(f, "rt", thread=os.cpu_count()) as gz:
		re_search = re.compile(r"([0-9]+\.[0-9]+(?:E[0-9]+)?)\0\[((?:.|\n(?:, ?))+)\]\0\[(.*)\]")
		while True:
			#gc.collect()
			# regex doesn't work on streams
			read_buffer = ""
			# keep the range as an even number since there shouldnt be more than a single newline in the alphabet
			for _ in range(120000):
				read_buffer += gz.readline()
				#print(read_buffer)
				#input()
			if read_buffer == "":
				# we probably reached the end of the file, this is a bad way to check eof though
				break
			
			matches = re.findall(re_search, read_buffer)
			
			pool = ThreadPool(os.cpu_count())
			results = pool.map(process, matches)
			pool.close()
			pool.terminate()
			
			for result in results:
				for k1, v1s in result.items():
					if k1 not in temp_data.keys():
						temp_data[k1] = {}
					for k2, v2 in v1s.items():
						if k2 not in temp_data[k1].keys():
							temp_data[k1][k2] = []
						temp_data[k1][k2].append(v2)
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

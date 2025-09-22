#!/usr/bin/python3

import sys
import os
import mgzip as gz
import json
import matplotlib.pyplot as plt
import csv
import Levenshtein as l

def populationDiversity(individualsById, currentPopulation):
	numPop = len(currentPopulation)
	lenIndividual = len(individualsById[currentPopulation[0]]["o"])
	sumDiversity = 0
	comparisons = 0
	for i in range(numPop):
		for j in range(numPop):
			if i == j:
				continue
			s1 = ''.join(individualsById[currentPopulation[i]]["o"])
			s2 = ''.join(individualsById[currentPopulation[j]]["o"])
			d = l.distance(s1, s2)
			sumDiversity += d / float(lenIndividual)
			#print(s1, s2, d, sumDiversity, lenIndividual)
			#input()
			comparisons += 1
	sumDiversity /= float(comparisons)
	return 1 - sumDiversity

def plotPopulationOverTime(openGz, basepath):
	# file,method,factor_lengths,ordering,fitness,ns_time,factor_split_vals,original_size,over_time_best_order,over_time_best_fitness,population_over_time
	reader = csv.reader(openGz)
	header = next(reader)
	for line in reader:
		if line[1] != "EACrossover":
			continue
		print(line[0])
		decoded = json.JSONDecoder().decode(line[header.index("population_over_time")])
		individualValuesOverTime = {}
		currentPopulation = []
		currentIterCount = 0
		prevIterCount = 0
		individualsById = {}
		diversityByIter = {}
		for improved in decoded:
			currentIterCount = int(improved["i"]) + 1
			print("Iteration %d" % improved["i"])
			# removedIds = []
			# the initial and final populations have no removed items
			if "r" in improved.keys():
				for individual in improved["r"]:
					# removedIds.append(individual["i"])
					print("Removing %s" % (individual["i"]))
					try:
						currentPopulation.remove(individual["i"])
					except ValueError:
						pass # new individuals which are not better than their parents are also 'removed'
			if isinstance(improved["p"], dict):
				# single improved individuals will be a dict and not list
				improved["p"] = [improved["p"]]
			for individual in improved["p"]:
				if individual["i"] not in currentPopulation:
					if individual["i"] not in individualValuesOverTime.keys():
						individualValuesOverTime[individual["i"]] = [None]*currentIterCount
					individualValuesOverTime[individual["i"]].append(int(individual["v"]))
					currentPopulation.append(individual["i"])
					individualsById[individual["i"]] = individual
			for id in currentPopulation:
				individualValuesOverTime[id] += ([individualValuesOverTime[id][-1]]*(currentIterCount - prevIterCount + 1))
			print(currentPopulation)
			prevIterCount = currentIterCount
			diversityByIter[currentIterCount] = populationDiversity(individualsById, currentPopulation)

		plt.clf()
		plt.figure(figsize=(8, 6), dpi=80)
		for k, v in individualValuesOverTime.items():
			plt.plot(range(len(v)), v)
		print(diversityByIter)
		plt.ylabel("Fitness")
		plt.xlabel("Time")
		ax = plt.gca()
		ax2 = ax.twinx()
		ax2.set_ylabel("Average population diversity")
		ax2.plot(diversityByIter.keys(), diversityByIter.values())
		plt.savefig(os.path.join(basepath, os.path.basename(line[0]) + ".popovertimeea.png"))

		print("Surviving population")
		print(currentPopulation)
		for id in currentPopulation:
			print("%s: %s" % (individualsById[id]["i"], individualsById[id]["l"]))

if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [output.csv.gz] [output base path]" % (sys.argv[0]))
		exit()
	
	csv.field_size_limit(sys.maxsize)
	with open(sys.argv[1], "rb") as f:
		with gz.open(f, "rt", thread=os.cpu_count()) as gz:
			plotPopulationOverTime(gz, sys.argv[2])

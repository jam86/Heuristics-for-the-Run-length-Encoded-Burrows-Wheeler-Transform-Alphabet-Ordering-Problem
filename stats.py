#!/usr/bin/python3

import sys
import csv
import gzip
import numpy as np
import statistics
import matplotlib.pyplot as plt
import ptitprince as pt
import statistics
import json
from scipy import stats as scistats
from brokenaxes import brokenaxes

def multimode(values):
	mode = []
	counts = {}
	for value in values:
		if value not in counts.keys():
			counts[value] = 0
		counts[value] += 1
	counts = dict(sorted(counts.items(), key=lambda item: item[1]))
	
	modal = None
	index = 0
	
	k = list(counts.keys())
	v = list(counts.values())
	length = len(k)
	while index < length and (modal is None or modal == v[index]):
		mode.append(k[index])
		index += 1
	return mode

def printingInnerFor(doPerFile, methods):
	for method, values in methods.items():
		mode = None
		try:
			mode = statistics.mode(values["improvement"])
		except statistics.StatisticsError:
			# there might be more than one mode
			mode = multimode(values["improvement"])
		
		print("Method %s, improvement: mean %d, median: %d, mode: %s" %(method, np.mean(values["improvement"]), statistics.median(values["improvement"]), mode))
		#print("Num: %d" % len(values["improvement"]))
		print("Method %s, Percentage improvement: mean %d, median: %d" %(method, np.mean(values["percentimprovement"]), statistics.median(values["percentimprovement"])))
		
		if not doPerFile:
			num = len(values["improvement"])
			plotDataForTextLength = {
				"textlength": [textlength] * num,
				"improvement": values["improvement"]
				#"method": [method] * num
			}
			
			plt.clf()
			ax = plt.gca()
			chart = pt.RainCloud(x = "textlength", y = "improvement", hue = None, data = plotDataForTextLength, ax = ax, width_viol = .7 , alpha = .65, dodge = True, pointplot = False, move = .2)
			chart.set_xticklabels(chart.get_xticklabels(), rotation=90)
			plt.tight_layout()
			plt.savefig(sys.argv[2] + "." + str(textlength) + "-" + method + ".png")
"""
need stats for:
max fitness ordering + fitness
min fitness ordering + fitness
default ordering fitness and rank
"""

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

def plotPerFile(plottingData, fl):
	plt.clf()
	plt.figure(figsize=(20, 16))
	#print(plottingData)
	
	if plottingData["permuted"]:
		combined = []
		for i in range(len(plotData["method"])):
			combined.append((
				plotData["method"][i], i
			))
		combined = sorted(combined, key=lambda x: x[0])
		labels = [x[0] for x in combined]
		combined = [x[1] for x in combined]
	else:
		combined = range(len(plotData["method"]))
		print("Not sorting")
		print(plottingData["method"])
		return
	
	#plt.plot(plottingData["improvement"])
	#plt.xticks(range(len(plottingData["method"])), plottingData["method"], rotation=45)
	permutedOriginalHeight = None
	c = 0
	max_height = None
	min_height = None
	
	for i in combined:
		if max_height is None:
			max_height = plottingData["percentimprovement"][i]
		else:
			max_height = max(plottingData["percentimprovement"][i], max_height)
		if min_height is None:
			min_height = plottingData["percentimprovement"][i]
		else:
			min_height = min(plottingData["percentimprovement"][i], min_height)
	
	if max_height > 0:
		broken_begin = int(max_height) - int(max_height / 100.0 * 5.0)
		print("Broken axis begins at {}".format(broken_begin))
		bax = brokenaxes(ylims=((broken_begin, broken_begin), (broken_begin, max_height)), hspace=.05)
	else:
		broken_begin = int(min_height) - int(min_height / 100.0 * 5.0)
		print("Broken axis begins at {}".format(broken_begin))
		bax = brokenaxes(ylims=((broken_begin, broken_begin), (broken_begin, min_height)), hspace=.05)
	
	for i in combined:
		if plottingData["permuted"]:
			b, = bax.bar(c, plottingData["percentimprovement"][i], label=plottingData["method"][i], width=1)[0]
			height = b.get_height()
		else:
			b = plt.bar(c, plottingData["percentimprovement"][i], label=plottingData["method"][i], width=1)[0]
			height = b.get_height()
		if plottingData["permuted"]:
			#bax.text(b.get_x() + b.get_width() / 2.0, height, "%.2f%%" % 
			#	(plottingData["percentimprovement"][i]), ha="center", va="top", rotation=90)
			if plottingData["method"][i] == '[A, C, G, T]' or plottingData["method"][i] == '[a, c, g, t]':
				permutedOriginalHeight = plottingData["percentimprovement"][i]
		else:
			bax.text(b.get_x() + b.get_width() / 2.0, height, "%.2fms\n%.2f%%" % 
				(plottingData["time"][i], plottingData["percentimprovement"][i]), ha="center", va="bottom")
		c += 1
	
	if plottingData["permuted"]:
		print(permutedOriginalHeight)
		l = len(plottingData["method"])
		#bax.plot(range(l), [permutedOriginalHeight] * l, "--")
		#ax.set_yscale("log")
		plt.title("improvement per permuted alphabet for \n" + plottingData["file"][0] + " (%db)" % plottingData["length"])
		bax.set_xlabel("Ordering permutation", labelpad=60)
		bax.set_xticks(range(len(plottingData["method"])), [plottingData["method"][i] for i in combined], rotation=90)
		bax.set_ylabel("Improvement in RLE size, -ve is a smaller file")
	else:
		plt.title("improvement per method for \n" + plottingData["file"][0] + " (%db)" % plottingData["length"])
		plt.xlabel("Method of alphabet ordering")
		plt.legend()
		plt.ylabel("Improvement in RLE size, -ve is a smaller file")
	#plt.tight_layout()
	
	plt.savefig(sys.argv[2] + "." + fl + ".png", transparent=False, dpi=200)
	plt.close()
	
	if not plottingData["permuted"]:
		return {}
	
	stats = {
		"max order": "",
		"min order": "",
		"default order fitness": "",
		"default order rank": ""
	}
	diffs_to_default = []
	percentImprovementPerOrdering = {}
	for i in combined:
		percentImprovementPerOrdering[plottingData["method"][i]] = plottingData["percentimprovement"][i]
	return {
		**stats,
		**make_stats(plottingData["improvement"])
	}, make_stats(plottingData["percentimprovement"]), percentImprovementPerOrdering

if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [output.csv.gz] [output plot base]" % (sys.argv[0]))
		exit()
	
	csv.field_size_limit(sys.maxsize)
	doPerFile = True
	doPlotPerFile = True
	
	improvementPerFilePerMethod = {}
	improvementPerLengthPerMethod = {}
	plotData = {
		"textlength": [],
		"improvement": [],
		"method": [],
		"file": [],
		"permuted": False
	}
	prevFile = None
	stats = {}
	stats_percent = {}
	improvement_stats = {}
	with open(sys.argv[1], "rb") as f:
		with gzip.open(f, "rt") as gz:
			reader = csv.reader(gz)
			#"file", "method", "factor_lengths", "ordering", "fitness"
			next(reader)
			for line in reader:
				if line[1] == "permute":
					continue
				textlength = 0
				for x in line[2].split(","):
					textlength += int(x)
				#print(line[4], totalLength)
				
				if line[1] in ["RLEWithoutBWT", "FlattenedEAFromFDAMovingTotalOrderAndMTF"]:
					continue
				
				if doPerFile:
					if line[0] not in improvementPerFilePerMethod.keys():
						improvementPerFilePerMethod[line[0]] = {}
					if line[1] not in improvementPerFilePerMethod[line[0]].keys():
						improvementPerFilePerMethod[line[0]][line[1]] = {
							"improvement": [],
							"percentimprovement": []
						}
					
					improvement = int(line[4]) - textlength
					improvementPerFilePerMethod[line[0]][line[1]]["improvement"].append(improvement)
					percentimprovement = (int(line[4]) - textlength) / float(textlength) * 100
					improvementPerFilePerMethod[line[0]][line[1]]["percentimprovement"].append(percentimprovement)
					
					if line[0] != prevFile:
						if prevFile is not None:
							stats[prevFile], stats_percent[prevFile], improvement_stats[prevFile] = plotPerFile(plotData, prevFile)
						prevFile = line[0]
						plotData = {
							"textlength": [],
							"improvement": [],
							"method": [],
							"file": [],
							"percentimprovement": [],
							"length": textlength,
							"time": [],
							"permuted": False
						}
					plotData["improvement"].append(improvement)
					plotData["percentimprovement"].append(percentimprovement)
					if line[1] == "permute":
						pass
					elif line[1] == "permuteFullText":
						print(line[3])
						if line[3] in plotData["method"]:
							print("Duplicated ordering {} with value {} and {}".format(line[3], plotData[line[3]]["improvement"], improvement))
						plotData["method"].append(line[3])
						plotData["permuted"] = True
					else:
						plotData["method"].append(line[1])
					plotData["file"].append(line[0])
					try:
						plotData["time"].append(float(line[5]) / 1_000_000)
					except:
						plotData["time"].append(-1)
				else:
					# files are in the format: [timestamp]-[text length]-[alphabet length].txt
					#textlength = line[0].split("-")[1]
					if textlength not in improvementPerLengthPerMethod.keys():
						improvementPerLengthPerMethod[textlength] = {}
					if line[1] not in improvementPerLengthPerMethod[textlength].keys():
						improvementPerLengthPerMethod[textlength][line[1]] = {
							"improvement": [],
							"percentimprovement": []
						}
					
					improvement = int(line[4]) - textlength
					improvementPerLengthPerMethod[textlength][line[1]]["improvement"].append(improvement)
					percentimprovement = (int(line[4]) - textlength) / float(textlength) * 100
					improvementPerLengthPerMethod[textlength][line[1]]["percentimprovement"].append(percentimprovement)
					plotData["textlength"].append(textlength)
					plotData["improvement"].append(improvement)
					#plotData["percentimprovement"].append(percentimprovement)
					plotData["method"].append(line[1])
			if doPlotPerFile:
				stats[prevFile], stats_percent[prevFile], improvement_stats[prevFile] = plotPerFile(plotData, prevFile)
	with open(sys.argv[2] + ".json", "w") as f:
		f.write(json.dumps(stats, indent=4, sort_keys=True))
	with open(sys.argv[2] + "-percent.json", "w") as f:
		f.write(json.dumps(stats_percent, indent=4, sort_keys=True))
	with open(sys.argv[2] + "-improvement.json", "w") as f:
		f.write(json.dumps(improvement_stats, indent=4, sort_keys=True))
	
	print("Values are fitness - total length, negative values are smaller compressed")
	if not doPerFile:
		for textlength, methods in improvementPerLengthPerMethod.items():
			print("Text length: %s" % (textlength))
			printingInnerFor(doPerFile, methods)
	else:
		for fl, methods in improvementPerFilePerMethod.items():
			print("File: %s" % (fl))
			printingInnerFor(doPerFile, methods)

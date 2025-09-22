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
import statsmodels.api as sm

if len(sys.argv) < 4:
	print("Usage: %s [data.dat.gz] [plot file] [original data directory] [options* (h)]" % (sys.argv[0]))
	exit()

averageOverTimePlot = False
for options in sys.argv[4:]:
	for option in options:
		if option in "hH":
			print("Options:\nA - average over time plot")
			exit()
		elif option in "aA":
			averageOverTimePlot = True
		else:
			print("Invalid option %s" % option)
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

def calculate_alphabet_size(path):
	with open(path, "rb") as f:
		alphabet = []
		while (byte := f.read(1)):
			if byte not in alphabet:
				alphabet.append(byte)
		return len(alphabet)

formatted = {
	"chart": [],
	"fitness": [],
}
with open(sys.argv[1], "rb") as f:
	with gzip.open(f, "rt") as gz: #, thread=os.cpu_count()) as gz:
		for line in gz:
			line = line.split('\0')
			#print(line)
			formatted["fitness"].append(int(line[0].replace(".0", "")))
			formatted["chart"].append(0)

improvements = []
improvements_xs = []
improvements_ys = []
last_best = None
for i, x in enumerate(formatted["fitness"]):
	if last_best is None or x < last_best:
		last_best = x
		improvements.append((i, x))
		improvements_xs.append(i)
		improvements_ys.append(x)
#print(improvements)
plt.clf()
plt.plot(improvements_xs, improvements_ys)
plt.xlabel("Step", fontsize=12)
plt.ylabel("Fitness", fontsize=12)
fname = os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", "")
plt.savefig("{}-improvements.png".format(fname), dpi=300)
plt.clf()

"""norm_stat = scistats.anderson(formatted["fitness"], "norm")
stats = {
	os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", ""): {
		"statistic": norm_stat[0],
		"critical value": norm_stat[1][-1],
		"significance level": norm_stat[2][-1]
	}
}"""
# null is that the values come from the normal distribution
norm_stat = scistats.normaltest(formatted["fitness"])
stats = {
	os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", ""): {
		"p-value": norm_stat[1]
	}
}
try:
	os.mkdir(os.path.join(sys.argv[2], "normal"))
except FileExistsError:
	pass
with open(os.path.join(sys.argv[2], "normal", os.path.basename(sys.argv[1]) + "-ks.json"), "w") as f:
	f.write(json.dumps(stats, sort_keys=True, indent=4))
sm.qqplot(np.array(formatted["fitness"]), scistats.norm)
plt.savefig(os.path.join(sys.argv[2], "normal", os.path.basename(sys.argv[1]) + "-ks.png"), dpi=300)
plt.close()
plt.clf()

if averageOverTimePlot:
	cumulativeAverages = []
	sortedFitness = sorted(formatted["fitness"])
	for i in range(len(formatted["fitness"])):
		cumulativeAverages.append(np.mean(sortedFitness[:i+1]))
	plt.plot(range(len(cumulativeAverages)), cumulativeAverages)
	plt.title("Cumulative mean full text BWT random sample for\n%s, %d samples" % (sys.argv[1], len(cumulativeAverages)), fontsize=12)
	plt.ylabel("Average Fitness", fontsize=12)
	plt.xlabel("Samples Taken", fontsize=12)
	
	plt.tight_layout()
	plt.savefig(os.path.join(sys.argv[2], os.path.basename(sys.argv[1]) + ".png"), dpi=300)
	plt.close()
else:
	outliers = True
	ax = plt.gca()
	chart = pt.RainCloud(x = "chart", y = "fitness", hue = None, data = formatted, ax = ax, box_showfliers=outliers, width_viol = .7 , alpha = .65, dodge = True, pointplot = False, move = .2)
	chart.set_xticklabels(chart.get_xticklabels(), rotation=90)
	#plt.xlabel("Text length"), fontsize=35)
	plt.ylabel("Fitness", fontsize=12)#, fontsize=35)
	fname = os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", "")
	#plt.title("Random sample full text BWT RLE spread for\n%s, %d samples" % (fname, len(formatted["fitness"])))

	plt.tight_layout()
	plt.savefig(os.path.join(sys.argv[2], os.path.basename(sys.argv[1]) + ".png"), dpi=300)
	plt.close()
	
	original_data_path = os.path.join(sys.argv[3], sys.argv[1].replace("cantrbry.csv.gz-", "").replace(".dat.gz", ""))
	filesize = os.path.getsize(original_data_path)
	alphabet_size = calculate_alphabet_size(original_data_path)
	
	stats = {
		os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", ""): {**make_stats(formatted["fitness"]), **{
			"original size": filesize,
			"alphabet size": alphabet_size
		}}
	}
	with open(os.path.join(sys.argv[2], os.path.basename(sys.argv[1]) + ".json"), "w") as f:
		f.write(json.dumps(stats, sort_keys=True, indent=4))
	
	percentage_diff = [(float(x) - filesize) / filesize * 100.0 for x in formatted["fitness"]]
	formatted["percentage_diff"] = percentage_diff
	stats = {
		os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", ""): {**make_stats(percentage_diff), **{
			"original size": filesize,
			"alphabet size": alphabet_size
		}}
	}
	try:
		os.mkdir(os.path.join(sys.argv[2], "percentage_diff"))
	except FileExistsError:
		pass
	with open(os.path.join(sys.argv[2], "percentage_diff", os.path.basename(sys.argv[1]) + "-percentage_diff.json"), "w") as f:
		f.write(json.dumps(stats, sort_keys=True, indent=4))
	
	try:
		os.mkdir(os.path.join(sys.argv[2], "percentage_diff_data"))
	except FileExistsError:
		pass
	with open(os.path.join(sys.argv[2], "percentage_diff_data", os.path.basename(sys.argv[1]) + "-percentage_diff.json"), "w") as f:
		f.write(json.dumps({
			os.path.basename(sys.argv[1]): formatted["percentage_diff"]
		}, sort_keys=True, indent=4))
	
	outliers = True
	ax = plt.gca()
	chart = pt.RainCloud(x = "chart", y = "percentage_diff", hue = None, data = formatted, ax = ax, box_showfliers=outliers, width_viol = .5 , alpha = .65, dodge = True, pointplot = False)#, move = .2)
	#ax.plot([-50, 50], [1, 1])
	chart.set_xticklabels(chart.get_xticklabels(), rotation=90)
	#plt.xlabel("Text length"), fontsize=35)
	plt.ylabel("Percentage change in filesize random sample - original", fontsize=12)#, fontsize=35)
	fname = os.path.basename(sys.argv[1]).replace("cantrbry.csv.gz-", "").replace(".dat.gz", "")
	#plt.title("Random sample full text BWT RLE percentage difference for\n%s, %d samples" % (fname, len(formatted["fitness"])))

	plt.tight_layout()
	plt.savefig(os.path.join(sys.argv[2], os.path.basename(sys.argv[1]) + "_percent_diff.png"), dpi=300)
	plt.close()


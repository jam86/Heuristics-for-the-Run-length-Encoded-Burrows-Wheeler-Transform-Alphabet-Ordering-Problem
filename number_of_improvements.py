#!/usr/bin/python3

import sys
import os
import json
import gzip
import glob
from numerize import numerize

local_search_methods = [
	"cantrbry-seed",
	"cantrbry-insert-seed",
]


if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [path to random samples] [path to local search data] [output file]" % (sys.argv[0]))
		exit()
	
	data_per_file = {}
	
	# random sample data
	for fpath in glob.glob(os.path.join(sys.argv[1], "*.dat.gz")):
		fname = os.path.basename(fpath).replace(".dat.gz", "").replace("cantrbry.csv.gz-", "")
		with open(fpath, "rb") as f:
			try:
				with gzip.open(f, "rt") as gz:
					improvements = 0
					steps = 0
					prev_value = None
					for line in gz:
						line = line.split('\0')
						fitness = int(line[0].replace(".0", ""))
						if prev_value is None or fitness < prev_value:
							prev_value = fitness
							improvements += 1
						steps += 1
					
					if fname not in data_per_file.keys():
						data_per_file[fname] = {}
					data_per_file[fname]["random"] = (improvements, steps)
			except:
				print("Data missing for {}".format(fpath))
				continue
	
	for search_method in local_search_methods:
		fpath = os.path.join(sys.argv[2], search_method, "improvements_per_run.json")
		data = None
		with open(fpath, "rt") as f:
			data = json.load(f)
		for fname in data_per_file.keys():
			for initial_ordering in data[fname]["counted_steps_per_run"].keys():
				if initial_ordering.startswith("Run Roman alphabet"):
					steps = data[fname]["counted_steps_per_run"][initial_ordering]
					break
			for initial_ordering in data[fname]["improvements_per_run"].keys():
				if initial_ordering.startswith("Run Roman alphabet"):
					improvements = data[fname]["improvements_per_run"][initial_ordering]
					break
			
			data_per_file[fname][search_method] = (improvements, steps)
	
	average_updates = {}
	total_improvements_per_method = {}
	for fname, data in data_per_file.items():
		for k, vs in data.items():
			improvements, steps = vs
			if k not in total_improvements_per_method.keys():
				total_improvements_per_method[k] = 0
			total_improvements_per_method[k] += improvements
	for k, v in total_improvements_per_method.items():
		total_improvements_per_method[k] /= float(len(data_per_file.keys()))
	
	for fname, data in data_per_file.items():
		for k, vs in data.items():
			improvements, steps = vs
			data_per_file[fname][k] = "{} ({})".format(improvements, numerize.numerize(steps))
	
	data_per_file = dict(sorted(data_per_file.items()))
	
	data_per_file["average"] = total_improvements_per_method
	
	with open(sys.argv[3], "wt") as f:
		f.write(json.dumps(data_per_file, indent=4))

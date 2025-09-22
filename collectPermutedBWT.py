#!/usr/bin/python3

import os
import sys
from multiprocessing import Pool as ThreadPool
import subprocess
import csv
import mgzip


def collect(f):
	inputPath = os.path.join(sys.argv[1], f)
	
	process = subprocess.Popen(["java", "-Xms8192m", "-Xmx32g", "-jar", sys.argv[3], inputPath, "permutations", "ungzipInputData"], stdout=subprocess.PIPE)
	stdoutdata, stderrdata = process.communicate()
	
	methods = {}
	fnaPart = None
	for line in stdoutdata.splitlines():
		line = line.decode("utf-8")
		if line.startswith(">"):
			fnaPart = line[1:]
			continue
		line = line.split("\0")
		if line[0] not in methods.keys():
			methods[line[0]] = []
		try:
			methods[line[0]].append((
				line[1],
				line[2],
				line[3],
				fnaPart
			))
		except:
			pass
	
	return (
		f,
		methods
	)

if __name__ == "__main__":
	if len(sys.argv) < 4:
		print("Usage: %s [data directory] [output.csv.gz] [minimizationFDA.jar]" % (sys.argv[0]))
		exit()
	
	files = []
	for f in os.listdir(sys.argv[1]):
		if f.endswith(".txt") or f.endswith(".fna.gz") or f.endswith(".fasta") or f.endswith(".gz"):
			files.append(f)
	
	print("{} files".format(len(files)))
	pool = ThreadPool(os.cpu_count())
	results = pool.map(collect, files)
	with open(sys.argv[2], "wb") as f:
		with mgzip.open(f, "wt", thread=os.cpu_count()) as gz:
			writer = csv.writer(gz)
			writer.writerow(["file", "method", "factor_lengths", "ordering", "fitness", "ns_time"])
			
			for result in results:
				for method, values in result[1].items():
					for value in values:
						name = None
						if value[3] is None:
							name = result[0]
						else:
							name = result[0] + " " + value[3]
						writer.writerow([
							name,
							method,
							value[0],
							value[1],
							value[2],
							""
						])

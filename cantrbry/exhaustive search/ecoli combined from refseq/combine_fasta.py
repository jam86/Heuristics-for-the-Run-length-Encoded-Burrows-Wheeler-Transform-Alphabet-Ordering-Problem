#!/usr/bin/python3

import csv
import os
import mgzip
import sys
import glob


def unique(data):
	uniques = []
	for x in data:
		if x not in uniques:
			uniques.append(x)
	return uniques


def read_fasta(fname):
	with open(fname, "rb") as _f:
		with mgzip.open(_f, "rt", thread=8) as f:
			readBuffer = ""
			reading = False
			protein = ""
			data = {}
			for line in f:
				if line.startswith(">"):
					if reading:
						data[protein] = readBuffer
					protein = line.replace(">", "")
					readBuffer = ""
					reading = True
				else:
					readBuffer += line.replace("\n", "")
			if reading:
				data[protein] = readBuffer
			
			return data


def contains_all(xs, ys):
	for x in xs:
		if x not in ys:
			return False
	return True


if __name__ == "__main__":
	if len(sys.argv) < 5:
		print("Usage: %s [fasta data path] [num to collect from, -1 for all] [output data file] [output file listing files used]" % (sys.argv[0]))
		exit()
	
	max_collect_num = int(sys.argv[2])
	collected_num = 0
	collected_files = []
	with open(sys.argv[3], "wb") as of:
		with mgzip.open(of, "wt", thread=8) as f:
			for fname in glob.glob(os.path.join(sys.argv[1], "*.*")):
				if max_collect_num > -1 and collected_num == max_collect_num:
					break
				data = read_fasta(fname)
				if len(data.keys()) > 1:
					raise Exception("More than 1 value in fasta")
				data = data[list(data.keys())[0]]
				uniques = unique(data)
				if not contains_all(["A", "T", "C", "G"], uniques):
					print("{} does not contain all of ATCG, {}".format(fname, uniques))
					continue
				if len(uniques) > 4:
					print("{} has more than 4 unique characters".format(fname))
					continue
				f.write(data)
				collected_num += 1
				collected_files.append(fname)
	with open(sys.argv[4], "w") as f:
		for fname in collected_files:
			f.write("{}\n".format(os.path.basename(fname)))

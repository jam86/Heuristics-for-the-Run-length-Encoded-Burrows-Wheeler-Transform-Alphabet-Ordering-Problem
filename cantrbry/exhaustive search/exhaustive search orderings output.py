#!/usr/bin/python3

# output orderings into individual files for use with bwt-gui

import gzip
import csv
import sys
import os

if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [output.csv.gz] [output directory]" % (sys.argv[0]))
		exit()
	
	with open(sys.argv[1], "rb") as f:
		with gzip.open(f, "rt") as gz:
			reader = csv.reader(gz)
			#"file", "method", "factor_lengths", "ordering", "fitness"
			next(reader)
			index = 0
			for line in reader:
				path = os.path.join(sys.argv[2], str(line[3]))
				if os.path.exists(path):
					print("Duplicated ordering {}".format(line[3]))
				with open(path, "w") as of:
					of.write(line[3])
				index += 1

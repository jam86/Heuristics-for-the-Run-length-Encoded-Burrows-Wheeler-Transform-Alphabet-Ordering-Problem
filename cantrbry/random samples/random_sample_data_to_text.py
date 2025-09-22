#!/usr/bin/python3

import sys
import gzip

if len(sys.argv) < 3:
	print("Usage: %s [data.dat.gz] [output.txt]" % (sys.argv[0]))
	exit()

with open(sys.argv[2], "wt") as of:
	with open(sys.argv[1], "rb") as f:
		with gzip.open(f, "rt") as gz:
			for line in gz:
				line = line.split('\0')
				fitness = int(line[0].replace(".0", ""))
				of.write("{}\n".format(fitness))

#!/usr/bin/python3

import csv
import os
import sys


if __name__ == "__main__":
	if len(sys.argv) < 2:
		print("Usage: %s [prokaryotes.csv]" % (sys.argv[0]))
		exit()
	
	with open(sys.argv[1]) as f:
		reader = csv.reader(f)
		for line in reader:
			#Organism Name	Organism Groups	Strain	BioSample	BioProject	Assembly	Level	Size(Mb)	GC%	Replicons	WGS	Scaffolds	CDS	Release Date	GenBank FTP	RefSeq FTP
			if line[15] == "":
				continue
			if line[11] != "1":
				continue
			print(line[15])

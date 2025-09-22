#!/usr/bin/python3

import sys

with open(sys.argv[1]) as f:
	after = {}
	prev = None
	for line in f:
		for char in line:
			if prev is not None:
				if prev not in after.keys():
					after[prev] = {}
				if char not in after[prev].keys():
					after[prev][char] = 0
				after[prev][char] += 1
			prev = char
		char = '\n'
		if prev not in after.keys():
			after[prev] = {}
		if char not in after[prev].keys():
			after[prev][char] = 0
		after[prev][char] += 1
	print(after)

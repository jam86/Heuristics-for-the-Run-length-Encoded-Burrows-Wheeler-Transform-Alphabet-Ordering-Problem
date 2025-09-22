import sys
import json
import csv

if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [input.json] [output.csv]" % (sys.argv[0]))
		exit()
	
	with open(sys.argv[1]) as f:
		json_data = json.load(f)
	
	with open(sys.argv[2], "w") as f:
		writer = csv.writer(f)
		

#!/usr/bin/python3

import os
import sys
import json
import glob

if __name__ == "__main__":
	if len(sys.argv) < 3:
		print("Usage: %s [data path] [output.json] [options*]" % (sys.argv[0]))
		exit()
	
	nested = False
	if len(sys.argv) > 3:
		args = sys.argv[3:]
		nested = "nested" in args
	
	files = glob.glob(os.path.join(sys.argv[1], "*.json"))
	data = {}
	for fname in files:
		with open(fname) as f:
			if nested:
				if len(data) > 0:
					for k, vs in json.load(f).items():
						if k in data.keys():
							data[k] = {**data[k], **vs}
						else:
							data[k] = vs
				else:
					data = {**data, **json.load(f)}
			else:
				#data = data | json.load(f)
				data = {**data, **json.load(f)}
	
	with open(sys.argv[2], "w") as f:
		f.write(json.dumps(data, indent=4, sort_keys=True))

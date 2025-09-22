#!/usr/bin/python3

import os
import sys
import glob

def combine(old, new, output):
	replacements = {
		"Run ChapinTate:": "Run InverseChapinTate:"
	}
	
	with open(output, "w") as f_out:
		existing_replacements = []
		if os.path.exists(old):
			with open(old) as f_old:
				for old_line in f_old:
					for k, v in replacements.items():
						if old_line.startswith(v):
							existing_replacements.append(k)
			
			with open(old) as f_old:
				for old_line in f_old:
					for k, v in replacements.items():
						if old_line.startswith(k) and k not in existing_replacements:
							old_line = old_line.replace(k, v)
					f_out.write(old_line)
		
		with open(new) as f_new:
			skipping_until_line_after_total = False
			for new_line in f_new:
				if skipping_until_line_after_total:
					if new_line.startswith("Total"):
						skipping_until_line_after_total = False
					continue
				else:
					for x in existing_replacements:
						if new_line.startswith(x):
							skipping_until_line_after_total = True
							break
					if not skipping_until_line_after_total:
						f_out.write(new_line)

if __name__ == "__main__":
	if len(sys.argv) < 4:
		print("Usage: %s [old data dir] [new data dir] [output]" % (sys.argv[0]))
		exit()
	
	for new_dir in glob.glob(os.path.join(sys.argv[2], "*")):
		if not os.path.isdir(new_dir):
			continue
		dirname = os.path.basename(new_dir)
		print("{}".format(dirname))
		try:
			os.mkdir(os.path.join(sys.argv[3], dirname))
		except FileExistsError:
			pass
		
		for new_file in glob.glob(os.path.join(new_dir, "*")):
			if not os.path.isfile(new_file):
				continue
			
			fname = os.path.basename(new_file)
			old_file = os.path.join(sys.argv[1], dirname, fname)
			
			output_file = os.path.join(sys.argv[3], dirname, fname)
			
			print("{} + {} -> {}".format(old_file, new_file, output_file))
			combine(old_file, new_file, output_file)

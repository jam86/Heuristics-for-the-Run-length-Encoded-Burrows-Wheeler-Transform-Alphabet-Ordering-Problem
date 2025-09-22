#!/usr/bin/python3

import sys
import json
import io
import math
import matplotlib.pyplot as plt
import seaborn as sns
import pandas as pd


def load_options(option_data):
	skipping_arg_indexes = []

	for index, option in enumerate(option_data):
		if index in skipping_arg_indexes:
			continue
		if option in options.keys():
			options[option] = not options[option]
			if option in option_arg_data.keys():
				for value_index, key in enumerate(option_arg_data[option].keys()):
					arg_index = index + value_index + 1
					if len(option_data) > arg_index:
						if option not in option_args:
							option_args[option] = {}
						option_args[option][key] = option_data[arg_index]
						skipping_arg_indexes.append(arg_index)
					else:
						raise Exception("Missing argument {} for option {}".format(key, option))
		else:
			if option == "h" or option == "help" or option == "?":
				print("Options:")
				for opt, description in descriptions.items():
					print("{}: {}".format(opt, description))
				exit(0)
			else:
				raise Exception("Unknown option {}".format(option))

def pre_process_data(old_data, skip_cols, ordering_cols):
	new_data = {}
	for row_k, _vs in old_data.items():
		new_row_data = {}
		for col_k, _ds in _vs.items():
			if col_k in skip_cols:
				continue
			new_row_data[col_k] = _ds
		if ordering_cols is not None and len(ordering_cols) > 0:
			new_row_data = collections.OrderedDict(sorted(new_row_data.items(), key=lambda _x: ordering_cols.index(_x[0]) if _x[0] in ordering_cols else 100))
		new_data[row_k] = new_row_data

	return new_data

def collect_columns(all_columns, all_data, mean_std_indexes, col_index_and_missing, columns_per_index,
					formatting_skip_indexes):
	for data_name, cols in data.items():
		col_keys = list(cols.keys())
		values = list(cols.values())

		columns_per_index.append(col_keys)

		col_indexes = []
		missing_indexes = []
		for index, col in enumerate(all_columns):
			if col not in col_keys: #and col not in formatting_skip_columns:
				missing_indexes.append(index)

		for col in col_keys:
			if col not in all_columns: #and col not in formatting_skip_columns:
				all_columns.append(col)
			col_indexes.append(all_columns.index(col))
			#if col in formatting_skip_columns:
			#	skip_index = all_columns.index(col)
			#	if skip_index not in formatting_skip_indexes:
			#		formatting_skip_indexes.append(skip_index)

		col_index_and_missing.append((col_indexes, missing_indexes))

	# combined = zip([ all_columns, columns_per_index

	return all_columns, all_data, mean_std_indexes, col_index_and_missing, columns_per_index, formatting_skip_indexes

if __name__ == "__main__":
	if len(sys.argv) < 2:
		print("Usage: %s [data.json] [options]" % (sys.argv[0]))
		exit()

	option_args = {}
	option_arg_data = {
		"formatting": {
			"filename": None,
		},
		"output": {
			"filename": None
		},
		"cmap": {
			"map_name": None
		},
		"rank": {},
		"fmt": {
			"fmt_string": None
		}
	}
	options = {
		"formatting": False,
		"output": False,
		"sort_columns": False,
		"cmap": False,
		"rank": False,
		"fmt": False
	}
	descriptions = {
		"formatting": "Pass a formatting config file, the next argument should be the file path",
		"output": "The output filename, the next argument should be the path",
		"cmap": "Pass a cmap name to use",
		"rank": "Rank the data"
	}
	if len(sys.argv) > 2:
		option_data = sys.argv[2:]
		load_options(option_data)
	
	formatting_skip_columns = []
	formatting_column_ordering = None
	formatting_column_rename = {}
	formatting_row_label_rename = {}
	if options["formatting"]:
		with open(option_args["formatting"]["filename"]) as f:
			formatting_data = json.load(f)

			if "options" in formatting_data.keys():
				load_options(formatting_data["options"])

			formatting_skip_columns = formatting_data[
				"skip_columns"] if "skip_columns" in formatting_data.keys() else []
			formatting_column_ordering = formatting_data[
				"column_ordering"] if "column_ordering" in formatting_data.keys() else []
			formatting_column_rename = formatting_data[
				"column_rename"] if "column_rename" in formatting_data.keys() else {}
			formatting_row_label_rename = formatting_data[
				"row_label_rename"] if "row_label_rename" in formatting_data.keys() else {}

	with open(sys.argv[1]) as f:
		data = json.load(f)

	data = pre_process_data(data, formatting_skip_columns, formatting_column_ordering)
	
	
	all_columns = []
	for k, v in data.items():
		for col_key in v.keys():
			if col_key not in all_columns:
				all_columns.append(col_key)
	if options["sort_columns"]:
		all_columns = sorted(all_columns)
	
	all_data = []
	mean_std_indexes = []
	col_index_and_missing = []
	columns_per_index = []
	formatting_skip_indexes = []
	all_columns, all_data, mean_std_indexes, col_index_and_missing, columns_per_index, formatting_skip_indexes \
		= collect_columns(all_columns,
						  all_data,
						  mean_std_indexes,
						  col_index_and_missing,
						  columns_per_index,
						  formatting_skip_indexes)
	
	index = 0
	num_cols = len(all_columns)
	row_labels = []
	col_labels = []
	for data_name, cols in data.items():
		col_keys = columns_per_index[index]
		values = list(cols.values())
		col_indexes, col_missing = col_index_and_missing[index]

		row_data = [None] * num_cols
		for i, k in enumerate(col_keys):
			if k in col_missing:
				continue

			x = values[i]
			if x is None:
				continue
			# val = round(x, 3)
			val = x
			row_data[col_indexes[i]] = val
			
			
		row_label = data_name
		if data_name in formatting_row_label_rename.keys():
			row_label = formatting_row_label_rename[data_name]
		for index in sorted(formatting_skip_indexes, reverse=True):
			del row_data[index]
		row_labels.append(row_label)
		if options["rank"]:
			ranks = range(len(row_data))
			cols = range(len(row_data))
			none_vals = []
			for val in row_data:
				none_vals.append(val is None)
			
			labelled_rows = sorted(zip(row_data, cols), key=lambda x: x[0] if x[0] is not None else sys.maxsize)
			ranked = zip(ranks, labelled_rows)
			
			row_data = [x + 1 if x is not None else None for x, _ in sorted(ranked, key=lambda z: z[1][1])]
			
			for i, is_none in enumerate(none_vals):
				if is_none:
					row_data[i] = None
			
			# print(row_data)
			# input()
		all_data.append(row_data)
		index += 1
	
	cmap = None
	if options["cmap"]:
		cmap = option_args["cmap"]["map_name"]
	
	# print(all_data)
	
	for i, label in enumerate(all_columns):
		if label in formatting_column_rename:
			all_columns[i] = formatting_column_rename[label]
	
	fmt_string = ".2f" if not options["fmt"] else option_args["fmt"]["fmt_string"]
	
	fig, ax = plt.subplots(figsize=(8, 6))
	df = pd.DataFrame(all_data)
	sns.heatmap(df, annot=True, fmt=fmt_string, xticklabels=all_columns, yticklabels=row_labels, cmap=cmap, ax=ax, mask=df.isnull())
	
	plt.tight_layout()
	if options["output"]:
		plt.savefig(option_args["output"]["filename"])
	else:
		plt.show()
	plt.close()

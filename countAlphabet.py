#!/usr/bin/python3

import sys
import string

unique_alphabet = []
with open(sys.argv[1], "rb") as f:
	while (byte := f.read(1)):
		if byte not in unique_alphabet:
			unique_alphabet.append(byte)

printable = bytes(string.printable, 'UTF-8')
print([x.decode("UTF-8") if x in printable else "0x" + x.hex() for x in unique_alphabet])
print(len(unique_alphabet))

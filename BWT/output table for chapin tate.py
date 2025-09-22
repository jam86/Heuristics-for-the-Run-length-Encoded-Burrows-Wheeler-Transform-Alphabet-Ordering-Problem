# the chapin tate ordering moves some characters to the beginning
# the lookup table is original char -> new position in the alphabet
chapinTateOrderLookupTableInts = [
		0, 1, 2, 3, 4, 5, 6, 7, 8, 9,
		10, 11, 12, 13, 14, 15, 16, 17, 18, 19,
		20, 21, 22, 23, 24, 25, 26, 27, 28, 29,
		30, 31, 32, 64, 34, 35, 36, 37, 38, 39,#    /* move ! next to ? */
		40, 41, 42, 43, 45, 44, 46, 47, 48, 49,#    /* +,-.  to  +-,.  */
		50, 51, 52, 53, 54, 55, 56, 57, 58, 59,
		60, 61, 62, 63, 33, 65, 70, 71, 72, 66,#    /*   AEIOUBCDGF   */
		74, 73, 75, 67, 83, 84, 77, 79, 80, 68,#    /*   HRLSMNPQJKTWVXYZ*/
		81, 82, 76, 78, 85, 69, 87, 86, 88, 89,
		90, 91, 92, 93, 94, 95, 96, 97, 102, 103,
		104, 98, 106, 105, 107, 99, 115, 116, 109, 111,
		112, 100, 113, 114, 108, 110, 117, 101, 119, 118,
		120, 121, 122, 123, 124, 125, 126, 127, 128, 129,
		130, 131, 132, 133, 134, 135, 136, 137, 138, 139,
		140, 141, 142, 143, 144, 145, 146, 147, 148, 149,
		150, 151, 152, 153, 154, 155, 156, 157, 158, 159,
		160, 161, 162, 163, 164, 165, 166, 167, 168, 169,
		170, 171, 172, 173, 174, 175, 176, 177, 178, 179,
		180, 181, 182, 183, 184, 185, 186, 187, 188, 189,
		190, 191, 192, 193, 194, 195, 196, 197, 198, 199,
		200, 201, 202, 203, 204, 205, 206, 207, 208, 209,
		210, 211, 212, 213, 214, 215, 216, 217, 218, 219,
		220, 221, 222, 223, 224, 225, 226, 227, 228, 229,
		230, 231, 232, 233, 234, 235, 236, 237, 238, 239,
		240, 241, 242, 243, 244, 245, 246, 247, 248, 249,
		250, 251, 252, 253, 254, 255
]
reverseChapinTateOrderLookupTableInts = list(range(0, 256))
for i in range(len(chapinTateOrderLookupTableInts)):
	reverseChapinTateOrderLookupTableInts[chapinTateOrderLookupTableInts[i]] = i;

alphabetSet = []
for i in range(0, 256):
	alphabetSet.append(i)


import json

ict = (sorted(alphabetSet, key=lambda x: reverseChapinTateOrderLookupTableInts[x]))
ct = (sorted(alphabetSet, key=lambda x: chapinTateOrderLookupTableInts[x]))


ct_hex = ["[space]" if x == " " else x for x in [chr(x).encode("unicode_escape").decode("ascii") if chr(x).isprintable() and x <= 128 else format(int.from_bytes(chr(x).encode("charmap")), "#x") for x in ct]]
rct_hex = ["[space]" if x == " " else x for x in [chr(x).encode("unicode_escape").decode("ascii") if chr(x).isprintable() and x <= 128 else format(int.from_bytes(chr(x).encode("charmap")), "#x") for x in ict]]

ct_json = {}
rct_json = {}

for i in range(0, 256):
	ct_json[i] = ct_hex[i]
	rct_json[i] = rct_hex[i]

with open("chapin_tate.json", "wt") as f:
	json.dump({
		"ct": ct_json,
		"rct": rct_json
	}, f, indent=4)


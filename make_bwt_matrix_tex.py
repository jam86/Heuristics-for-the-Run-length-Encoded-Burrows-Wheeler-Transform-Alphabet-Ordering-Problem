import sys
import subprocess

def tex_escape(text):
    return text.replace("_", " ").replace("%", "\\%").replace("$", "\\$")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Usage: %s [input file] [input alphabet ordering (a, b, c, ...)] [minimizationFDA.jar]" % (sys.argv[0]))
        exit()

    process = subprocess.Popen(["java", "-jar", sys.argv[3], sys.argv[1], "outputBWTMatrix", sys.argv[2]], stdout=subprocess.PIPE)
    stdoutdata, stderrdata = process.communicate()

    print(stdoutdata)

    lines = [x[1:-1].split(", ") for x in stdoutdata.decode("UTF-8").split("\n")]
    width = len(lines[0])

    output = "\\[\n\tM = \\begin{vmatrix}\n\t\tF" + ''.join(["&"]*(width - 2)) + "L\\\\\n\t\t\\hline\\\\\n"
    for line in lines:
        line = [tex_escape(x) for x in line]
        output += "\t\t" + '&'.join(line) + "\\\\\n"
    output += "\t\t\\end{vmatrix}\n\\]"

    print(output)

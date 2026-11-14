import glob
import xml.etree.ElementTree as ET

rows, tot = [], [0, 0, 0]
for f in sorted(glob.glob('**/build/test-results/**/TEST-*.xml', recursive=True)):
    r = ET.parse(f).getroot()
    t, fl, e, s = (int(r.get(k, 0)) for k in ('tests', 'failures', 'errors', 'skipped'))
    tot[0] += t
    tot[1] += fl + e
    tot[2] += s
    if fl + e:
        rows.append(f"| ❌ `{r.get('name')}` | {fl + e} falha(s) |")
print(f"### Testes: {tot[0]} executados, {tot[1]} falharam, {tot[2]} ignorados\n")
if rows:
    print("| Classe | Resultado |\n|---|---|")
    print("\n".join(rows))

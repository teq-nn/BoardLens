"""Generate a local integration fixture. Never alter the input archive."""
import sys
import zipfile
from pathlib import Path
with zipfile.ZipFile(sys.argv[1]) as source, zipfile.ZipFile(sys.argv[2],"x",8) as output:
    for name in source.namelist():
        if name.endswith('.kicad_sch'):
            output.writestr('audio_endpoint-main/'+Path(name).name, source.read(name))
    lines=['(kicad_pcb (version 20240108) (gr_rect(start 0 0)(end 40 24)(layer "Edge.Cuts"))']
    for i,(ref,value,x,y) in enumerate([('U1','AD1938',10,7),('J4','Test',30,7),('U2','Test',10,17),('R25','Test',30,17)]):
        layer='B.Cu' if i==1 else 'F.Cu'
        lines.append(f'''(footprint "Test" (at {x} {y})(layer "{layer}")
        (property "Reference" "{ref}" (at 0 0)(layer "F.Fab")(hide yes))
        (property "Value" "{value}" (at 0 2)(layer "F.Fab")(hide yes))
        (pad "1" smd rect (at -4 0)(size 2 4)(layers "{layer}"))
        (pad "2" smd rect (at 4 0)(size 2 4)(layers "{layer}")))''')
    output.writestr('audio_endpoint-main/audio_endpoint.kicad_pcb','\n'.join(lines)+')')

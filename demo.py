import zipfile
pcb=['(kicad_pcb (version 20240108) (gr_rect (start 100 80)(end 136 102)(layer "Edge.Cuts"))']
sch=['''(kicad_sch (version 20231120) (lib_symbols
(symbol "Demo:R" (symbol "R_1_1" (rectangle (start -3 1.3)(end 3 -1.3))
(pin passive line (at -5 0 0)(length 2)(name "~")(number "1"))
(pin passive line (at 5 0 180)(length 2)(name "~")(number "2"))))
(symbol "Demo:D" (symbol "D_1_1"
(polyline (pts(xy -2 2)(xy 2 0)(xy -2 -2)(xy -2 2)))
(polyline (pts(xy 2 2)(xy 2 -2)))
(pin passive line (at -5 0 0)(length 3)(name "~")(number "1"))
(pin passive line (at 5 0 180)(length 3)(name "~")(number "2")))))''']
for i,y in enumerate([86,96],1):
 for x,k,v in [(110,'R','330R'),(126,'D','LED')]:
  pcb.append(f'''(footprint "Demo:{k}" (layer "F.Cu")(at {x} {y})
  (property "Reference" "{k}{i}" (at 0 -3 0)(layer "F.SilkS"))
  (fp_rect (start -3 -1.6)(end 3 1.6)(layer "F.SilkS"))
  (property "Value" "{v}" (at 0 3)(layer "F.Fab"))
  (pad "1" smd rect (at -2 0)(size 1.6 2)(layers "F.Cu"))
  (pad "2" smd rect (at 2 0)(size 1.6 2)(layers "F.Cu")))''')
  sch.append(f'''(symbol (lib_id "Demo:{k}")(unit 1)(at {x} {y} 0)
  (property "Reference" "{k}{i}" (at {x} {y-3} 0))
  (property "Value" "{v}" (at {x} {y+3} 0)))''')
 for x1,x2 in [(104,108),(112,124),(128,132)]:
  pcb.append(f'(segment (start {x1} {y})(end {x2} {y})(width 0.6)(layer "F.Cu"))')
 for x in (104,132):pcb.append(f'(via (at {x} {y})(size 2)(drill 1)(layers "F.Cu" "B.Cu"))')
 for x1,x2 in [(100,105),(115,121),(131,136)]:sch.append(f'(wire (pts (xy {x1} {y})(xy {x2} {y})))')
 for x,t in [(100,'+5V'),(136,'GND')]:sch.append(f'(label "{t}"(at {x} {y} {180 if x==100 else 0}))')
for x in (104,132):pcb.append(f'(segment (start {x} 86)(end {x} 96)(width 0.8)(layer "B.Cu"))')
with zipfile.ZipFile('src/main/assets/Demo.zip','w',8) as z:
 for k,lines in [('pcb',pcb),('sch',sch)]:z.writestr('Twin LED.kicad_'+k,'\n'.join(lines)+')')

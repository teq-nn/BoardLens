# BoardLens design pass

A phone held in one hand, with a precise selection ready to paste into an engineering conversation.

Use ink #0D1721 for the drawing field, slate #172937 for controls, silkscreen #EFF6FC for titles, steel #A4BBCF for hints, plated gold #FFCE76 for the selection and solder mask #59E3C2 for navigation. Keep KiCad copper colors independent of controls.

Use Android sans-serif-medium for file names at 18 sp and actions at 14 sp, regular at 12 sp for tool labels. Use system monospace for component text and measured coordinates where digits must align.

    A · side palette           B · thumb controls
    file          ZIP          file                 ZIP
    tabs                       schematic    PCB      3D
    drawing    | fit           drawing
               | find
               | area          scale           visible copper
    selection  | copy          fit  find  area  layers  files
                               selection             copy

Choose B to keep the canvas full width. Left-align the file and measured selection. Center tools over their labels. Keep the active view underlined and preserve drawing space. A makes the right edge hard to select.

The first pass repeated a generic pill shape and the file action. Replace the tabs with a flat instrument strip, add an actual millimeter scale and color-coded active copper layers, and give selection and copy the same plated-gold treatment. Let the scale change with the drawing. Keep touch actions near the thumb. Measure coordinates in file space regardless of zoom.

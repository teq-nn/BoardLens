package app.boardlens;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.zip.*;

public class SheetIndexTest {
 static Map<String,File> files=new HashMap<>();
 static void add(String name,byte[] content)throws Exception{
  File f=File.createTempFile("lens-test",".sch");f.deleteOnExit();
  Files.write(f.toPath(),content);files.put(name,f);
 }
 static void check(boolean test){if(!test)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  String root="project/main.kicad_sch";
  add(root,("(kicad_sch(uuid ROOT)(sheet(uuid A)(property \"Sheetfile\" \"sub/a.kicad_sch\"))"+
   "(sheet(uuid B)(property \"Sheetfile\" \"sub/a.kicad_sch\")))").getBytes());
  add("project/sub/a.kicad_sch","(kicad_sch(sheet(uuid C)(property \"Sheetfile\" \"../part.kicad_sch\")))".getBytes());
  add("project/part.kicad_sch",("(kicad_sch(symbol(uuid ID)(property \"Reference\" \"R1\")"+
   "(instances(project main(path /ROOT/A/C(reference R1))(path /ROOT/B/C(reference R2)))))"+
   "(sheet(uuid D)(property \"Sheetfile\" \"main.kicad_sch\")))").getBytes());
  add("other.kicad_sch","(kicad_sch(symbol(property \"Reference\" \"J8\")))".getBytes());
  SheetIndex db=new SheetIndex(files,root);
  check(db.find("R2","/B/C/ID","").path.equals("/ROOT/B/C"));
  check(db.find("r1","","").parent.file.equals("project/sub/a.kicad_sch"));
  check(db.find("J8","","")==null);
  check(db.pages.size()==5);
  System.out.println("Nested folders, instances, cycles and isolation OK");
  if(args.length==0)return;
  files.clear();
  try(ZipFile zip=new ZipFile(args[0])){
   for(ZipEntry e:Collections.list(zip.entries()))if(e.getName().endsWith(".kicad_sch")){
    String name=e.getName();add(name,zip.getInputStream(e).readAllBytes());
    if(name.endsWith("/audio_endpoint.kicad_sch"))root=name;
   }
  }
  db=new SheetIndex(files,root);
  check(db.find("U1","","").file.endsWith("/codec.kicad_sch"));
  check(db.find("J4","","").file.endsWith("/analog_in.kicad_sch"));
  check(db.find("U2","","").file.endsWith("/mcu_io.kicad_sch"));
  int count=0;
  for(SheetIndex.Page p:db.pages)for(SheetIndex.Symbol sym:db.cache.get(p.file).symbols){
   check(db.find(sym.at(p.path),p.path+"/"+sym.id,"")==p);count++;
  }
  System.out.println("Resolved "+count+" symbols across "+db.pages.size()+" sheets");
 }
}

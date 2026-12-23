package app.boardlens;

import java.io.*;
import java.util.*;
import static app.boardlens.Design.*;

/** Compact per-project lookup. Keep only links and symbol identities, never rendered sheets. */
final class SheetIndex {
 static final class Page {
  final String file,path;
  final Page parent;
  Page(String file,String path,Page parent){this.file=file;this.path=path;this.parent=parent;}
  boolean contains(String name){
   for(Page p=this;p!=null;p=p.parent)if(p.file.equals(name))return true;
   return false;
  }
 }
 static final class Symbol {
  final String id,ref;
  final Map<String,String> instances=new HashMap<>();
  Symbol(N n){
   id=n.g("uuid");ref=n.prop("Reference");
   for(N project:n.n("instances").c)for(N path:project.c)
    if(path.has("reference"))instances.put(path.s(0),path.g("reference"));
  }
  String at(String path){return instances.getOrDefault(path,ref);}
 }
 static final class Sheet {
  final String id;
  final Map<String,String> children=new LinkedHashMap<>();
  final List<Symbol> symbols=new ArrayList<>();
  Sheet(N root){
   id=root.g("uuid");
   for(N n:root.c){
    if(n.k.equals("sheet"))children.put(n.g("uuid").isEmpty()?"@"+children.size():n.g("uuid"),n.prop("Sheetfile"));
    if(n.k.equals("symbol"))symbols.add(new Symbol(n));
   }
  }
 }
 final Map<String,File> files;
 final Map<String,Sheet> cache=new HashMap<>();
 final List<Page> pages=new ArrayList<>();
 final String root;
 SheetIndex(Map<String,File> files,String root){this.files=files;this.root=root;}
 static String relative(String file,String target){
  return new File(new File(file).getParent(),target.replace((char)92,'/')).toPath().normalize().toString();
 }
 Sheet load(String file)throws IOException{
  Sheet sheet=cache.get(file);
  if(sheet==null){
   String data=new String(java.nio.file.Files.readAllBytes(files.get(file).toPath()),"UTF-8");
   sheet=new Sheet(new Design.Reader(data).read(0));cache.put(file,sheet);
  }
  return sheet;
 }
 void build()throws IOException{
  if(!pages.isEmpty())return;
  Sheet first=load(root);
  ArrayDeque<Page> queue=new ArrayDeque<>();
  queue.add(new Page(root,"/"+first.id,null));
  while(!queue.isEmpty()&&pages.size()<4096){
   Page page=queue.remove();
   Sheet sheet;
   try{sheet=load(page.file);}catch(IOException|RuntimeException e){continue;}
   pages.add(page);
   for(Map.Entry<String,String> e:sheet.children.entrySet()){
    String key=relative(page.file,e.getValue());
    if(files.containsKey(key)&&key.endsWith(".kicad_sch")&&!page.contains(key)&&queue.size()<4096)
     queue.add(new Page(key,page.path+"/"+e.getKey(),page));
   }
  }
 }
 Page find(String ref,String link,String current)throws IOException{
  build();
  Page match=null;
  for(Page page:pages){
   for(Symbol sym:cache.get(page.file).symbols){
    if(!ref.equalsIgnoreCase(sym.at(page.path)))continue;
    String full=page.path+"/"+sym.id;
    if(!sym.id.isEmpty()&&!link.isEmpty()&&(full.equals(link)||full.endsWith("/"+link.replaceFirst("^/",""))))return page;
    if(match==null||page.file.equals(current))match=page;
   }
  }
  return match;
 }
}

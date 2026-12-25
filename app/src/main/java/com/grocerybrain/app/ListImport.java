package com.grocerybrain.app;

import java.util.*;

/** Parses user-supplied text or a CSV spreadsheet without performing list mutations. */
public final class ListImport {
  static final int MAX_ITEMS=500;
  public static final class Entry {
    public final String name, quantity, store, notes, category;
    public final boolean purchased;
    Entry(String name,String quantity,String store,boolean purchased,String notes){
      this(name,quantity,store,purchased,notes,"");
    }
    Entry(String name,String quantity,String store,boolean purchased,String notes,String category){
      this.name=name.trim();this.quantity=quantity.trim();this.store=store.trim();this.purchased=purchased;this.notes=notes.trim();this.category=category.trim();
    }
    public String toString(){return (purchased?"✓ ":"• ")+(quantity.isEmpty()?"":quantity+" ")+name+(store.isEmpty()?"":"  ·  "+store)+(notes.isEmpty()?"":"  ·  "+notes);}
  }
  public static List<Entry> parse(String source, Collection<String> stores){
    if(source==null||source.trim().isEmpty())return Collections.emptyList();
    source=source.replaceFirst("^\\uFEFF","").replace("\r\n","\n").replace('\r','\n');
    List<Entry> entries=new ArrayList<>();
    if(source.split("\n",2)[0].toLowerCase(Locale.ROOT).matches(".*(?:item|name)[\" ]*(?:,|\\t).*")){
      char delimiter=source.split("\n",2)[0].contains("\t")?'\t':',';
      List<List<String>> rows=table(source,delimiter);
      if(rows.isEmpty())return entries;
      List<String> header=rows.get(0);Map<String,Integer> indexes=new HashMap<>();
      for(int i=0;i<header.size();i++)indexes.put(header.get(i).trim().toLowerCase(Locale.ROOT),i);
      Integer ni=indexes.get("item");if(ni==null)ni=indexes.get("name");
      if(ni!=null){
        for(int i=1;i<rows.size();i++){List<String> row=rows.get(i);String name=get(row,ni);if(name.trim().isEmpty())continue;
          String flag=get(row,indexes.get("purchased")).trim().toLowerCase(Locale.ROOT);
          add(entries,new Entry(name,get(row,indexes.get("quantity")),get(row,indexes.get("store")),Arrays.asList("true","yes","1","checked","x","done").contains(flag),get(row,indexes.get("notes")),get(row,indexes.get("category"))));
        }
        return entries;
      }
    }
    for(String line:source.split("\n")){
      String s=line.trim().replaceFirst("^[-*•▪◦]\\s+","");if(s.isEmpty())continue;
      boolean done=s.matches("(?i)^\\s*(?:\\[[x✓]\\]|[✓✔☑])\\s*.*");
      s=s.replaceFirst("(?i)^\\s*(?:[-*•▪◦]|\\[[ x✓]\\]|[✓✔☑☐]|[0-9]+[.)])\\s*","").trim();
      if(s.isEmpty()||s.matches("(?i)^(shopping|grocery)( list)?[: ]*$"))continue;
      java.util.regex.Matcher paren=java.util.regex.Pattern.compile("^(.+?)\\s*\\((\\d+(?:[./]\\d+)?)\\)$").matcher(s);
      String parenQty="";
      if(paren.matches()){s=paren.group(1).trim();parenQty=paren.group(2);}
      List<VoiceParser.Command> cmds=VoiceParser.parse(s,stores);
      if(cmds.size()==1 && cmds.get(0).action==VoiceParser.Action.ADD){
        VoiceParser.Command c=cmds.get(0);add(entries,new Entry(c.name,parenQty.isEmpty()?c.quantity:parenQty,c.store,done,""));
      }else{
        // A line is one item even when it contains commas, 'and', or command-like words.
        add(entries,new Entry(s,parenQty,"",done,""));
      }
    }
    return entries;
  }
  static String get(List<String> row,Integer idx){return idx==null||idx>=row.size()?"":row.get(idx);}
  static void add(List<Entry> rows, Entry e){if(e.name.isEmpty())return;if(rows.size()>=MAX_ITEMS)throw new IllegalArgumentException("Import up to 500 items at a time.");rows.add(e);}
  static List<List<String>> table(String input,char delimiter){
    List<List<String>> rows=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false;
    for(int i=0;i<input.length();i++){
      char c=input.charAt(i);
      if(quoted){if(c=='"'){if(i+1<input.length()&&input.charAt(i+1)=='"'){cell.append('"');i++;}else quoted=false;}else cell.append(c);}
      else if(c=='"'&&cell.length()==0)quoted=true;
      else if(c==delimiter){row.add(cell.toString());cell.setLength(0);}
      else if(c=='\n'){row.add(cell.toString());rows.add(row);row=new ArrayList<>();cell.setLength(0);}
      else cell.append(c);
    }
    if(quoted)throw new IllegalArgumentException("A CSV quote is not closed. Correct it and try again.");
    if(cell.length()>0||!row.isEmpty()){row.add(cell.toString());rows.add(row);}
    return rows;
  }
}

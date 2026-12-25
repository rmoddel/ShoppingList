package com.grocerybrain.app;
import java.util.*;
import java.util.regex.*;

public final class VoiceParser {
  public enum Action { ADD, REMOVE, CHECK, UNCHECK, SWITCH }
  public static final class Command {
    public final Action action; public final String name, quantity, store;
    public Command(Action a,String n,String q,String s){ action=a; name=n; quantity=q; store=s; }
    public String toString(){return action+" "+(quantity.isEmpty()?"":quantity+" ")+name+(store.isEmpty()?"":" · "+store);}
  }
  static final Map<String,String> nums=new HashMap<>();
  static {String[] words={"zero","one","two","three","four","five","six","seven","eight","nine","ten","eleven","twelve","thirteen","fourteen","fifteen","sixteen","seventeen","eighteen","nineteen","twenty"}; for(int i=0;i<words.length;i++)nums.put(words[i],String.valueOf(i));}
  static final String PREFIX="(?i)^(?:(?:please )?add|need|buy|put|pick up|get)\\s+";
  static final Pattern Q=Pattern.compile("(?i)^(\\d+(?:[./]\\d+)?|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen|eighteen|nineteen|twenty|a|an|half)\\s+(?:(dozen|pounds?|lbs?|ounces?|oz|packages?|packs?|bags?|bottles?|boxes?|cans?|containers?|jars?|gallons?|litres?|liters?)\\s+(?:of\\s+)?)?(.+)$");
  public static List<Command> parse(String text,Collection<String> stores) {
    List<Command> out=new ArrayList<>(); if(text==null)return out; text=text.trim(); if(text.isEmpty())return out;
    Matcher swi=Pattern.compile("(?i)^(?:switch to|go to|select store|shopping at|store is)\\s+(.+?)[.!]?$").matcher(text);
    if(swi.matches()){out.add(new Command(Action.SWITCH,swi.group(1).trim(),"",""));return out;}
    // Preserve common compound item names before separating dictated lists.
    text=text.replaceAll("(?i)mac(?:aroni)? and cheese","mac & cheese").replaceAll("(?i)bread and butter pickles","bread & butter pickles");
    String[] parts=text.split("(?i)\\s*(?:,|;|\\n|\\s+and\\s+|\\s+then\\s+)\\s*");
    Action inherited=Action.ADD;
    for(String raw:parts){
      String s=raw.trim().replaceAll("[.!?]+$","").trim();if(s.isEmpty())continue;
      Action action=inherited;
      String[][] prefixes={{"uncheck ","mark not bought ","mark unpurchased "},{"check off ","mark bought ","mark purchased ","got ","bought "},{"remove ","delete from list ","take off "}};
      Action[] acts={Action.UNCHECK,Action.CHECK,Action.REMOVE}; boolean explicit=false;
      for(int i=0;i<prefixes.length;i++){for(String prefix:prefixes[i])if(s.toLowerCase(Locale.ROOT).startsWith(prefix)){action=acts[i];s=s.substring(prefix.length()).trim();explicit=true;break;}if(explicit)break;}
      if(s.matches(PREFIX+".*")){action=Action.ADD;explicit=true;s=s.replaceFirst(PREFIX,"");}
      if(explicit)inherited=action;
      String store="";
      Matcher sm=Pattern.compile("(?i)^(.*?)\\s+(?:from|at)\\s+(.+)$").matcher(s);
      if(sm.matches()){String candidate=sm.group(2).trim();for(String st:stores)if(st.equalsIgnoreCase(candidate)){store=st;s=sm.group(1).trim();break;}}
      String qty="";
      if(action==Action.ADD){Matcher qm=Q.matcher(s);if(qm.matches()){String v=qm.group(1).toLowerCase(Locale.ROOT);v=nums.getOrDefault(v,v.equals("a")||v.equals("an")?"1":v.equals("half")?"½":v);qty=v+(qm.group(2)==null?"":" "+qm.group(2));s=qm.group(3).trim();}else{
          Matcher trailing=Pattern.compile("^(.+?)\\s+(\\d+(?:[./]\\d+)?)$").matcher(s);
          if(trailing.matches()){s=trailing.group(1);qty=trailing.group(2);}
      }}
      s=s.replace("mac & cheese","mac and cheese").replace("bread & butter pickles","bread and butter pickles").trim();
      if(!s.isEmpty())out.add(new Command(action,s,qty,store));
    }
    return out;
  }
}

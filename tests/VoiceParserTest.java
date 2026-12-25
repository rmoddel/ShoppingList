import com.grocerybrain.app.VoiceParser;
import java.util.*;
public class VoiceParserTest{
  static final List<String> stores=Arrays.asList("Costco","Evergreen","Aldi","Home Depot");
  static void req(boolean x,String m){if(!x)throw new AssertionError(m);}
  public static void main(String[] a){
    var c=VoiceParser.parse("Add two chickens, onions and three dozen eggs from Evergreen",stores);
    req(c.size()==3,"three items");req(c.get(0).quantity.equals("2"),"word quantity");req(c.get(2).quantity.equals("3 dozen"),"dozen");req(c.get(2).store.equals("Evergreen"),"store");
    c=VoiceParser.parse("check off milk and eggs, remove chicken",stores);req(c.size()==3,"commands");req(c.get(1).action==VoiceParser.Action.CHECK,"inherited check");req(c.get(2).action==VoiceParser.Action.REMOVE,"remove");
    c=VoiceParser.parse("switch to Costco",stores);req(c.get(0).action==VoiceParser.Action.SWITCH,"store switch");
    c=VoiceParser.parse("mac and cheese, bread and butter pickles",stores);req(c.size()==2,"compound foods");req(c.get(0).name.equals("mac and cheese"),"preserve food");
    c=VoiceParser.parse("Crispix 2",stores);req(c.get(0).quantity.equals("2"),"trailing quantity");
    c=VoiceParser.parse("one Rich's Whip",stores);req(c.get(0).name.equals("Rich's Whip"),"apostrophe");
    c=VoiceParser.parse("uncheck milk",stores);req(c.get(0).action==VoiceParser.Action.UNCHECK,"uncheck");
    req(VoiceParser.parse("   ",stores).isEmpty(),"empty");
    System.out.println("PASS: 8 parser scenarios");
  }
}

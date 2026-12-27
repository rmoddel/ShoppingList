package com.grocerybrain.app;
import org.json.JSONObject;
public class DataTest {
  static class Mem implements Data.Repository {
    String saved;
    public JSONObject load(){return saved==null?null:new JSONObject(saved);}
    public void save(JSONObject j){saved=j.toString();}
  }
  static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
  public static void main(String[] args)throws Exception{
    Mem mem=new Mem();Data a=new Data(mem);
    req(a.items().length()==0,"empty current list");
    String costco=Data.byName(a.stores(),"Costco").optString("id");
    Data sample=new Data(new Mem());
    JSONObject trip=sample.newTrip("");
    Data.put(trip,"store",costco);sample.save();
    Data restored=new Data(sample.repo);
    req(restored.listName(restored.currentTrip()).isEmpty(),"optional name");
    req(restored.addItem("Rice","1","").optString("store").equals(costco),"list store persisted");
    req(restored.defaultStore("override").equals("override"),"explicit store wins");
    JSONObject legacy=Data.obj("name","Shopping list "+new java.text.SimpleDateFormat("MMM d",java.util.Locale.getDefault()).format(new java.util.Date(0)),"created",0L);
    req(restored.listName(legacy).isEmpty(),"legacy automatic date hidden");
    Data.put(legacy,"name","Sunday dinner");
    req(restored.listName(legacy).equals("Sunday dinner"),"custom name kept");
    String food=a.food("Eggs").optString("id");int count=a.foods().length();
    JSONObject first=a.addItem("Eggs","2",costco);
    req(a.foods().length()==count,"reuse food");
    JSONObject again=a.addItem("eggs","3",costco);
    req(first==again && "5".equals(first.optString("quantity")),"merge quantity");
    Data.put(first,"checked",true);
    JSONObject next=a.addItem("Eggs","1",costco);
    req(!next.optString("id").equals(first.optString("id")),"new pending while retaining purchased");
    String oldTrip=a.currentTrip().optString("id");a.newTrip("Tomorrow");req(a.items().length()==0,"isolated trip");
    a.addItem("Eggs","1",costco);a.save();
    Data b=new Data(mem);req(b.currentTrip().optString("name").equals("Tomorrow"),"persist trip");
    req(b.items().length()==1,"persist item");req(b.items().optJSONObject(0).optString("food").equals(food),"referential data");
    Data.put(b.state,"trip",oldTrip);req(b.items().length()==2,"original trip preserved");req(b.foodInUse(food),"prevent deletion of referenced food");
    java.util.List<ListImport.Entry> imported=ListImport.parse("Item,Quantity,Store,Purchased,Notes\nApples,2,New Market,TRUE,Small",java.util.Collections.emptyList());
    req(b.importEntries(imported,"")==1,"import CSV");
    req(b.importEntries(imported,"")==0,"skip exact duplicates");
    req(Data.byName(b.stores(),"New Market")!=null,"create store from CSV");
    JSONObject apple=b.items().optJSONObject(b.items().length()-1);req(apple.optBoolean("checked")&&apple.optString("notes").equals("Small"),"import fields");
    b.save();Data c=new Data(mem);req(c.items().length()==3,"import persisted");
    System.out.println("PASS: local model, reusable foods, merged quantities, separate trips, persisted reload, import");
  }
}

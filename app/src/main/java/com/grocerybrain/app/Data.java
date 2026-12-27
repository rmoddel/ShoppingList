package com.grocerybrain.app;
import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Data {
  interface Repository { JSONObject load() throws Exception; void save(JSONObject state) throws Exception; }
  static final class LocalRepository implements Repository {
    final AtomicFile file;
    LocalRepository(Context c){file=new AtomicFile(new File(c.getFilesDir(),"grocerybrain.json"));}
    public JSONObject load() throws Exception{
      if(!file.getBaseFile().exists() && !new File(file.getBaseFile().getPath()+".bak").exists() && !new File(file.getBaseFile().getPath()+".new").exists())return null;
      return new JSONObject(new String(file.readFully(),StandardCharsets.UTF_8));
    }
    public void save(JSONObject j) throws Exception{
      FileOutputStream out=file.startWrite();try{out.write(j.toString().getBytes(StandardCharsets.UTF_8));file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}
    }
  }
  JSONObject state;
  final Repository repo;
  Data(Repository repo) throws Exception{this.repo=repo;state=repo.load();if(state==null){state=initial();save();}}
  static JSONObject obj(Object... kv){JSONObject j=new JSONObject();try{for(int i=0;i<kv.length;i+=2)j.put(String.valueOf(kv[i]),kv[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;}
  static void put(JSONObject j,String k,Object v){try{j.put(k,v);}catch(JSONException e){throw new IllegalArgumentException(e);}}
  static String id(){return UUID.randomUUID().toString();}
  static String norm(String s){return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
  static JSONArray arr(JSONObject j,String k){JSONArray a=j.optJSONArray(k);if(a==null){a=new JSONArray();put(j,k,a);}return a;}
  static List<JSONObject> list(JSONArray a){List<JSONObject> out=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null)out.add(j);}return out;}
  JSONArray stores(){return arr(state,"stores");} JSONArray foods(){return arr(state,"foods");} JSONArray trips(){return arr(state,"trips");}
  JSONArray categories(){return arr(state,"categories");} JSONArray brands(){return arr(state,"brands");}
  static JSONObject byId(JSONArray a,String id){for(JSONObject j:list(a))if(j.optString("id").equals(id))return j;return null;}
  static JSONObject byName(JSONArray a,String name){for(JSONObject j:list(a))if(norm(j.optString("name")).equals(norm(name)))return j;return null;}
  static String display(String s){s=s.trim();return s.isEmpty()?s:s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1);}
  JSONObject currentTrip(){JSONObject t=byId(trips(),state.optString("trip"));return t==null?trips().optJSONObject(0):t;}
  JSONArray items(){return arr(currentTrip(),"items");}
  String storeName(String id){JSONObject s=byId(stores(),id);return s==null?"Unassigned":s.optString("name");}
  JSONObject store(String name){JSONObject s=byName(stores(),name);if(s==null){s=obj("id",id(),"name",display(name),"color","#176C5B","icon","","sort",stores().length());stores().put(s);}return s;}
  JSONObject food(String name){JSONObject f=findFood(name);if(f==null){f=obj("id",id(),"name",display(name),"category",Categories.guess(name),"brand","","variant","","store","","aliases","","notes","");foods().put(f);}return f;}
  JSONObject findFood(String name){JSONObject f=byName(foods(),name);if(f!=null)return f;String n=norm(name);for(JSONObject x:list(foods()))for(String alias:x.optString("aliases").split("[,;]"))if(!alias.trim().isEmpty()&&norm(alias).equals(n))return x;
    for(JSONObject x:list(foods())){String base=norm(x.optString("name"));if(n.equals(base+"s")||base.equals(n+"s"))return x;}return null;}
  void rememberBrand(String name){name=name.trim();if(name.isEmpty())return;for(int j=0;j<brands().length();j++)if(brands().optString(j).equalsIgnoreCase(name))return;brands().put(name);}
  List<JSONObject> sortedStores(){List<JSONObject> sorted=list(stores());Collections.sort(sorted,Comparator.comparingInt(s->s.optInt("sort",0)));return sorted;}
  JSONObject addItem(String name,String quantity,String storeId){
     JSONObject f=food(name);String fid=f.optString("id");storeId=defaultStore(storeId);String st=storeId.isEmpty()?f.optString("store"):storeId;
     for(JSONObject item:list(items()))if(item.optString("food").equals(fid)&&item.optString("store").equals(st)&&!item.optBoolean("checked")&&item.optString("variant").equals(f.optString("variant"))&&item.optString("brand").equals(f.optString("brand"))){if(!quantity.isEmpty()){String old=item.optString("quantity");try{long a=Long.parseLong(old),b=Long.parseLong(quantity);put(item,"quantity",String.valueOf(a+b));}catch(Exception e){put(item,"quantity",old.isEmpty()?quantity:old+" + "+quantity);}}return item;}
     JSONObject i=obj("id",id(),"food",fid,"store",st,"quantity",quantity,"brand",f.optString("brand"),"variant",f.optString("variant"),"price","","notes","","checked",false);
     items().put(i);return i;
  }
  int importEntries(List<ListImport.Entry> entries,String fallbackStore){
    int added=0;
    for(ListImport.Entry e:entries){
      JSONObject f=food(e.name);
      String provided=e.category.trim().isEmpty()?Categories.known(e.notes):e.category.trim();
      if(!provided.isEmpty()){String known=Categories.known(provided);String effective=known.isEmpty()?provided:known;if(!e.category.isEmpty()||Categories.resolve(f.optString("category"),e.name).equals(Categories.OTHER))put(f,"category",effective);}
      String sid=e.store.isEmpty()?defaultStore(fallbackStore):store(e.store).optString("id");
      String fid=f.optString("id");
      boolean duplicate=false;
      for(JSONObject i:list(items()))if(i.optString("food").equals(fid)&&i.optString("store").equals(sid)&&i.optString("quantity").equals(e.quantity)&&i.optBoolean("checked")==e.purchased&&i.optString("notes").equals(e.notes)){duplicate=true;break;}
      if(duplicate)continue;
      items().put(obj("id",id(),"food",fid,"store",sid,"quantity",e.quantity,"brand",f.optString("brand"),"variant",f.optString("variant"),"price","","notes",e.notes,"checked",e.purchased));
      added++;
    }
    return added;
  }
  String listName(JSONObject trip){
    String name=trip.optString("name");
    if(trip.has("store"))return name;
    String old="Shopping list "+new java.text.SimpleDateFormat("MMM d",Locale.getDefault()).format(new Date(trip.optLong("created")));
    return name.equals(old)||name.equals("Current shopping")||name.equals("Shopping list")?"":name;
  }
  String defaultStore(String explicit){
    return explicit.isEmpty()?currentTrip().optString("store"):explicit;
  }
  JSONObject newTrip(String n){JSONObject t=obj("id",id(),"name",n.trim(),"store","","created",System.currentTimeMillis(),"items",new JSONArray());trips().put(t);put(state,"trip",t.optString("id"));return t;}
  void save() throws Exception{repo.save(state);}
  static void remove(JSONArray a,String id){for(int i=0;i<a.length();i++)if(a.optJSONObject(i)!=null&&a.optJSONObject(i).optString("id").equals(id)){a.remove(i);return;}}
  boolean foodInUse(String id){for(JSONObject t:list(trips()))for(JSONObject i:list(arr(t,"items")))if(i.optString("food").equals(id))return true;return false;}
  static JSONObject initial(){
    JSONArray cats=new JSONArray();for(String c:Categories.ORDER)cats.put(c);
    JSONArray stores=new JSONArray();for(String n:new String[]{"Costco","Aldi","ShopRite","Grocery Store","Home Goods"})stores.put(obj("id",id(),"name",n,"color","#176C5B","icon","","sort",stores.length()));
    JSONArray foods=new JSONArray();
    String[][] seed={{"Eggs","Dairy"},{"Milk","Dairy"},{"Bread","Bakery"},{"Onions","Produce"},{"Potatoes","Produce"},{"Chicken","Meat & Fish"},{"Rice","Pantry"},{"Apples","Produce"}};
    for(String[] f:seed)foods.put(obj("id",id(),"name",f[0],"category",f[1],"brand","","variant","","store","","aliases","","notes",""));
    JSONArray items=new JSONArray();
    JSONObject t=obj("id",id(),"name","","created",System.currentTimeMillis(),"items",items);
    return obj("version",1,"stores",stores,"foods",foods,"categories",cats,"brands",new JSONArray(),"trips",new JSONArray().put(t),"trip",t.optString("id"),"activeStore","","shoppingMode",false);
  }
}

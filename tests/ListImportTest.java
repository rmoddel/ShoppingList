package com.grocerybrain.app;
import java.util.*;
public class ListImportTest {
  static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
  public static void main(String[] args){
    List<String> stores=Arrays.asList("Costco","Aldi");
    List<ListImport.Entry> a=ListImport.parse("Shopping list\n- Milk\n2 eggs from Costco\n[x] Bread\nBeans, rice and cheese\nremove chicken",stores);
    require(a.size()==5,"five lines");require(a.get(1).quantity.equals("2")&&a.get(1).store.equals("Costco"),"quantity/store");
    require(a.get(2).purchased,"check mark");require(a.get(3).name.equals("Beans, rice and cheese"),"literal compound");require(a.get(4).name.equals("remove chicken"),"no destructive mutations");
    a=ListImport.parse("Item,Quantity,Store,Purchased,Notes\r\n\"Apples, red\",2,Market,TRUE,\"Use \"\"small\"\" ones\"\r\nMilk,1,,FALSE,\r\n",stores);
    require(a.size()==2&&a.get(0).name.equals("Apples, red")&&a.get(0).purchased&&a.get(0).notes.equals("Use \"small\" ones"),"CSV quotes");
    require(a.get(0).store.equals("Market"),"new store data");
    a=ListImport.parse("Item\tStore\tQuantity\nBread\tAldi\t2",stores);require(a.size()==1&&a.get(0).quantity.equals("2"),"TSV");
    require(ListImport.parse("",stores).isEmpty(),"empty");
    a=ListImport.parse("Flour (2)\nCream cheese\nMilk (WIC)\nBread and butter pickles",stores);
    require(a.size()==4&&a.get(0).name.equals("Flour")&&a.get(0).quantity.equals("2")&&a.get(2).name.equals("Milk (WIC)"),"parenthetical quantity; preserve labels");
    a=ListImport.parse("Item,Quantity,Category\nRice,2,Pantry",stores);require(a.size()==1&&a.get(0).category.equals("Pantry"),"category column");
    try{ListImport.parse("Item,Quantity\n\"bad,2",stores);throw new AssertionError("malformed CSV");}catch(IllegalArgumentException expected){}
    System.out.println("PASS: shopping list text, checked items, CSV, TSV, safe import");
  }
}

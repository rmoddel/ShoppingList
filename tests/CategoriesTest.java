package com.grocerybrain.app;
public class CategoriesTest {
 static void check(String n,String expected){if(!Categories.guess(n).equals(expected))throw new AssertionError(n+": "+Categories.guess(n));}
 public static void main(String[] args){
  check("Cucumbers",Categories.PRODUCE);check("Salmon",Categories.MEAT);check("Greek yogurt",Categories.DAIRY);check("Frozen peas",Categories.FROZEN);check("Chocolate chips",Categories.PANTRY);check("Baby food jars - banana (WIC)",Categories.HOME);check("Orange juice",Categories.DRINKS);check("Paper plates",Categories.HOME);check("Brown rice",Categories.PANTRY);check("Miscellaneous",Categories.OTHER);
  if(!Categories.resolve("Meat & Fish","Pastrami").equals(Categories.MEAT))throw new AssertionError("legacy category");
  if(!Categories.resolve("Other","Potatoes").equals(Categories.PRODUCE))throw new AssertionError("legacy uncategorized item");
  if(!Categories.resolve("Custom","Unknown").equals("Custom"))throw new AssertionError("custom category");
  System.out.println("PASS: category rules and legacy category compatibility");
 }
}

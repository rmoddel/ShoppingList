package com.grocerybrain.app;
import java.util.*;
/** Small deterministic on-device grocery categories. No models, network, or personal shopping data. */
final class Categories {
 static final String PRODUCE="Produce", MEAT="Meat, deli & fish", DAIRY="Dairy & prepared foods", FROZEN="Frozen", PANTRY="Pantry & bakery", DRINKS="Drinks & snacks", HOME="Baby & household", OTHER="Other";
 static final List<String> ORDER=Arrays.asList(PRODUCE,MEAT,DAIRY,FROZEN,PANTRY,DRINKS,HOME,OTHER);
 static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();}
 static boolean has(String text,String... words){String hay=" "+text+" ";for(String w:words)if(hay.contains(" "+w+" "))return true;return false;}
 static String known(String raw){String n=normalize(raw);if(n.isEmpty())return "";for(String c:ORDER)if(normalize(c).equals(n))return c;
   switch(n){case "meat fish":case "meat":case "deli":case "fish":return MEAT;case "dairy":case "prepared foods":return DAIRY;case "pantry":case "bakery":return PANTRY;case "beverages":case "drinks":case "drinks siyum":case "snacks":return DRINKS;case "household":case "baby":case "cleaning":return HOME;default:return "";}}
 static String guess(String name){String n=normalize(name);
   if(has(n,"baby food","baby jar","baby jars","formula","diaper","diapers","wipes","napkin","napkins","paper plates","plastic plates","paper towels","trash bags","foil","challah pans","baking pans","forks","spoons","cups","detergent","soap","tissues","toilet paper","cleaner","bleach"))return HOME;
   if(has(n,"frozen","ice cream","puff pastry","fries","broccoli florets","ice pops","frozen pizza"))return FROZEN;
   if(has(n,"juice","water","soda","seltzer","tea","coffee","nosh","snacks","chips","pretzels")&&!has(n,"chocolate chips"))return DRINKS;
   if(has(n,"chicken","turkey","beef","meat","liver","flanken","pastrami","bologna","salami","deli","hot dogs","hot dog","salmon","tuna","gefilte fish","fish","steak","ground beef","sausage","brisket","cutlets"))return MEAT;
   if(has(n,"milk","milks","cheese","yogurt","yoghurt","cream","butter","eggs","egg","dips","dip","coleslaw","sour cream","cottage cheese","hummus","salad dressing"))return DAIRY;
   if(has(n,"carrot","carrots","lettuce","pepper","peppers","cucumber","cucumbers","grape","grapes","potatoes","potato","onion","onions","parsnip","parsnips","avocado","avocados","clementine","clementines","fruit","fruits","apple","apples","banana","bananas","orange","oranges","pear","pears","melon","watermelon","tomato","tomatoes","broccoli","cauliflower","celery","mushroom","mushrooms","garlic","lemon","lemons","berries","strawberries","blueberries","spinach","kale","cabbage","zucchini","squash","herbs","vegetables","produce"))return PRODUCE;
   if(has(n,"macaroni","pasta","rice","farfel","kneidel","matzo","matzah","flour","yeast","chocolate","bread","rolls","bagels","cake","dessert","cookies","sugar","salt","oil","cereal","oats","beans","lentils","crackers","sauce","don pepino","marshmallow fluff","jam","honey","vinegar","spices","baking powder"))return PANTRY;
   return OTHER;
 }
 static String resolve(String stored,String name){String known=known(stored);if(known.equals(OTHER)||stored.trim().isEmpty())return guess(name);return known.isEmpty()?stored:known;}
 static int rank(String category){int i=ORDER.indexOf(category);return i<0?ORDER.size()-1:i;}
}

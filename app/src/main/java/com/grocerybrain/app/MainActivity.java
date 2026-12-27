package com.grocerybrain.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.net.Uri;

public final class MainActivity extends Activity {
  final int BG=0xffffffff, WHITE=0xffffffff, INK=0xff192522, MUTED=0xff606b68, ACCENT=0xff176c5b, LINE=0xffe6eae9;
  Data db; String page="Shopping", filter=""; boolean onlyActive=false; LinearLayout root, list, nav, top; AutoCompleteTextView input; EditText search; TextView summary; SpeechRecognizer recognizer; boolean listening=false, voiceInput=false;
  static final int PICK_LIST=41;
  int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
  @Override public void onCreate(Bundle b){super.onCreate(b);try{db=new Data(new Data.LocalRepository(this));}catch(Exception e){new AlertDialog.Builder(this).setTitle("Your saved list could not be opened").setMessage("Shopping List will not overwrite your existing data. Close the app and try again.").setPositiveButton("Close",(d,w)->finish()).setCancelable(false).show();return;}
    render();if(b==null)receive(getIntent());}
  @Override public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receive(i);}
  void receive(Intent i){
    if(i==null||db==null||!Intent.ACTION_SEND.equals(i.getAction()))return;
    String type=i.getType();Uri uri=i.getParcelableExtra(Intent.EXTRA_STREAM);
    if(type!=null&&type.startsWith("image/")){toast("Read the paper elsewhere, then share or paste its text.");return;}
    if(uri!=null){readList(uri);return;}
    String value=i.getStringExtra(Intent.EXTRA_TEXT);
    if(value!=null&&!value.trim().isEmpty())reviewImport(value);
  }
  void importMenu(){new AlertDialog.Builder(this).setTitle("Import list").setItems(new String[]{"Paste or type text","Choose CSV or text file"},(d,w)->{if(w==0)pasteList();else pickFile();}).show();}
  void pasteList(){
    String text="";
    try{android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(clipboard!=null&&clipboard.hasPrimaryClip()){ClipData c=clipboard.getPrimaryClip();if(c!=null&&c.getItemCount()>0){CharSequence t=c.getItemAt(0).coerceToText(this);if(t!=null&&t.length()<=1024*1024)text=t.toString();}}}catch(Exception ignored){}
    reviewImport(text);
  }
  void pickFile(){
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
    i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/plain","text/csv","text/tab-separated-values","application/csv","application/vnd.ms-excel"});
    try{startActivityForResult(i,PICK_LIST);}catch(ActivityNotFoundException e){toast("No compatible file picker found.");}
  }
  @Override protected void onActivityResult(int req,int result,Intent data){
    super.onActivityResult(req,result,data);if(db!=null&&req==PICK_LIST&&result==RESULT_OK&&data!=null&&data.getData()!=null)readList(data.getData());
  }
  void readList(Uri uri){
    try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
      if(in==null)throw new IOException("File unavailable");byte[] buf=new byte[8192];int n;
      while((n=in.read(buf))!=-1){if(out.size()+n>1024*1024)throw new IOException("List is larger than 1 MB");out.write(buf,0,n);}
      String t=new String(out.toByteArray(),StandardCharsets.UTF_8);if(t.indexOf(0)>=0)throw new IOException("Use a CSV or plain text file");
      reviewImport(t);
    }catch(Exception e){toast("Could not read file. Choose a UTF-8 CSV or text file up to 1 MB.");}
  }
  void reviewImport(String text){
    if(db==null)return;
    LinearLayout box=form();
    EditText entry=new EditText(this);entry.setTextColor(INK);entry.setTextSize(17);entry.setGravity(Gravity.TOP);entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);entry.setMinLines(7);entry.setMaxLines(12);entry.setHint("Paste a list, one item per line");entry.setText(text);add(box,entry,-2);
    CheckBox newTrip=new CheckBox(this);newTrip.setText("Start a new list (keep this one in history)");add(box,newTrip,-2);
    TextView info=txt("Items are automatically categorized. Your existing items aren't removed.",13,MUTED,false);add(box,info,-2);
    AlertDialog edit=new AlertDialog.Builder(this).setTitle("Paste shopping list").setView(formScroll(box)).setNegativeButton("Cancel",null).setPositiveButton("Add items",null).create();
    edit.setOnShowListener(v->edit.getButton(-1).setOnClickListener(q->{
      final List<ListImport.Entry> entries;try{entries=ListImport.parse(entry.getText().toString(),names(db.stores()));if(entries.isEmpty()){entry.setError("Enter at least one item");return;}}catch(IllegalArgumentException ex){entry.setError(ex.getMessage());return;}
      JSONObject before;try{before=new JSONObject(db.state.toString());}catch(JSONException e){toast("Couldn't prepare import.");return;}
      try{if(newTrip.isChecked())db.newTrip("");
        int added=db.importEntries(entries,newTrip.isChecked()?"":active());Data.put(db.state,"activeStore","");db.save();edit.dismiss();setPage("Shopping");toast(added+" added"+(entries.size()>added?" · "+(entries.size()-added)+" already on list":""));
      }catch(Exception e){db.state=before;toast("Couldn't save; your original list is unchanged.");}
    }));edit.show();
  }
  boolean save(){try{db.save();return true;}catch(Exception e){toast("Couldn't save. Please free space and retry.");return false;}}
  void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
  GradientDrawable bg(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
  TextView txt(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
  LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
  LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
  void pad(View v,int left,int top,int right,int bottom){v.setPadding(dp(left),dp(top),dp(right),dp(bottom));}
  void add(LinearLayout l,View v,int h){l.addView(v,new LinearLayout.LayoutParams(-1,h<0?h:dp(h)));}
  void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
  TextView button(String text,boolean filled,Runnable click){TextView b=txt(text,15,filled?WHITE:ACCENT,true);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(48));pad(b,12,10,12,10);b.setBackground(bg(filled?ACCENT:WHITE,12,filled?0:LINE));b.setClickable(true);b.setOnClickListener(v->click.run());return b;}
  void weight(LinearLayout l,View v,float w){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,w);p.setMargins(dp(3),0,dp(3),0);l.addView(v,p);}
  TextView chip(String label,boolean filled,Runnable f){TextView t=button(label,filled,f);t.setTextSize(14);return t;}
  String active(){return db.state.optString("activeStore");}
  boolean mode(){return db.state.optBoolean("shoppingMode");}
  void setActive(String val){Data.put(db.state,"activeStore",val);save();render();}
  void setPage(String p){page=p;filter="";render();}
  final int SOFT=0xfff3f5f4;
  final Map<String,String> drafts=new HashMap<>();
  String displayedTrip;
  ProgressBar progress;
  ImageButton action(int icon,String label,Runnable click,boolean primary){
    ImageButton b=new ImageButton(this);
    b.setImageResource(icon);
    b.setColorFilter(primary?WHITE:INK);
    b.setContentDescription(label);
    b.setTooltipText(label);
    b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    pad(b,12,12,12,12);
    b.setBackground(new android.graphics.drawable.RippleDrawable(
      ColorStateList.valueOf(0x3379958e),bg(primary?INK:0,24,0),bg(INK,24,0)));
    b.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));
    b.setOnClickListener(v->click.run());
    return b;
  }
  void tab(String key,String name,int icon){
    boolean selected=page.equals(key);
    LinearLayout cell=vertical();
    cell.setGravity(Gravity.CENTER);
    cell.setMinimumHeight(dp(60));
    ImageView image=new ImageView(this);
    image.setImageResource(icon);
    image.setColorFilter(selected?ACCENT:MUTED);
    image.setBackground(bg(selected?0xffdef4eb:0,16,0));
    pad(image,0,4,0,4);
    cell.addView(image,new LinearLayout.LayoutParams(dp(54),dp(32)));
    TextView caption=txt(name,12,selected?ACCENT:MUTED,selected);
    caption.setGravity(Gravity.CENTER);
    add(cell,caption,-2);
    cell.setSelected(selected);
    cell.setContentDescription(name);
    cell.setOnClickListener(v->{if(!selected){hideKeyboard();setPage(key);}});
    nav.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
  }
  void bottomBar(){
    nav=row();pad(nav,4,4,4,5);
    tab("Shopping","Shop",R.drawable.ui_shop);
    tab("Trips","Lists",R.drawable.ui_lists);
    tab("Catalog","Foods",R.drawable.ui_foods);
    tab("Stores","Settings",R.drawable.ui_settings);
    add(root,nav,-2);
  }
  void render(){
    if(db==null)return;
    if(input!=null&&displayedTrip!=null)drafts.put(displayedTrip,input.getText().toString());
    displayedTrip=db.currentTrip().optString("id");
    input=null;summary=null;progress=null;
    root=vertical();root.setBackgroundColor(BG);
    // Android 15+ edge-to-edge: apply system and keyboard insets to content.
    root.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets bars;if(Build.VERSION.SDK_INT>=30){bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());android.graphics.Insets ime=in.getInsets(WindowInsets.Type.ime());if(nav!=null)nav.setVisibility(ime.bottom>bars.bottom?View.GONE:View.VISIBLE);v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));}else{v.setPadding(0,in.getSystemWindowInsetTop(),0,in.getSystemWindowInsetBottom());}return in;});
    root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();root.requestApplyInsets();
    getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    if(mode()&&page.equals("Shopping"))getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    top=vertical();pad(top,18,8,18,4);add(root,top,-2);
    boolean shopping=page.equals("Shopping");
    JSONObject current=db.currentTrip();
    LinearLayout title=row();
    String name=shopping?db.listName(current):page.equals("Catalog")?"Foods":page.equals("Stores")?"Stores & settings":"Lists";
    TextView heading=txt(name.isEmpty()?"Shopping list":name,26,INK,true);
    heading.setMaxLines(2);heading.setEllipsize(TextUtils.TruncateAt.END);
    title.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
    title.setMinimumHeight(dp(48));
    add(top,title,-2);
    if(shopping){
      heading.setOnClickListener(v->editList(current));
      title.addView(action(R.drawable.ui_edit,"Edit list",()->editList(current),false));
      title.addView(action(R.drawable.ui_more,"More options",this::moreMenu,false));
      badges(top,current);
      if(!active().isEmpty())add(top,button("Filter: "+db.storeName(active())+"  ×",false,()->setActive("")),-2);
      summary=txt("",13,MUTED,false);pad(summary,1,10,0,6);add(top,summary,-2);
      progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
      progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
      progress.setProgressBackgroundTintList(ColorStateList.valueOf(LINE));
      add(top,progress,6);
    }else if(page.equals("Catalog"))makeSearch("Search foods");
    ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);list=vertical();pad(list,16,2,16,16);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    if(shopping){
      composer();
      String draft=drafts.get(displayedTrip);
      if(draft!=null&&!draft.isEmpty())input.setText(draft,false);
    }
    bottomBar();
    renderList();
  }
  void moreMenu(){
    String[] opts={"Edit list","New list","Filter items by store","Share list",
      mode()?"Show purchased items":"Hide purchased items"};
    new AlertDialog.Builder(this).setItems(opts,(d,w)->{
      switch(w){
        case 0:editList(db.currentTrip());break;
        case 1:newList();break;
        case 2:chooseStore();break;
        case 3:shareList();break;
        case 4:Data.put(db.state,"shoppingMode",!mode());save();render();break;
      }
    }).show();
  }
  TextView badge(String label,int color){
    TextView v=txt(label,13,ACCENT,true);
    v.setGravity(Gravity.CENTER);v.setMaxLines(2);v.setEllipsize(TextUtils.TruncateAt.END);v.setBackground(bg(color,14,color));
    pad(v,9,4,9,4);
    return v;
  }
  void badges(LinearLayout box,JSONObject trip){
    LinearLayout tags=row();
    String date=java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new Date(trip.optLong("created")));
    String store=trip.optString("store");
    tags.addView(badge(date,SOFT),new LinearLayout.LayoutParams(-2,-2));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
    lp.leftMargin=dp(6);
    tags.addView(badge(store.isEmpty()?"No store":db.storeName(store),0xffdef4eb),lp);
    add(box,tags,-2);
  }
  void newList(){editList(null);}
  void editList(JSONObject trip){
    boolean create=trip==null;
    LinearLayout box=form();
    EditText name=field(box,"List name (optional)",create?"":db.listName(trip));
    name.setSingleLine(true);
    ArrayList<String> labels=new ArrayList<>(),ids=new ArrayList<>();
    labels.add("No store");ids.add("");
    for(JSONObject st:db.sortedStores()){
      labels.add(st.optString("name"));ids.add(st.optString("id"));
    }
    Spinner store=select(box,"List store",labels,"No store");
    store.setSelection(create?0:Math.max(0,ids.indexOf(trip.optString("store"))));
    add(box,txt("Used for new items. Existing item stores stay the same.",14,MUTED,false),-2);
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle(create?"New list":"Edit list")
      .setView(formScroll(box)).setNegativeButton("Cancel",null)
      .setPositiveButton(create?"Create":"Save",null).create();
    dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(b->{
      String n=name.getText().toString().trim();
      JSONObject previous;
      try{previous=new JSONObject(db.state.toString());}catch(JSONException e){toast("Could not edit list");return;}
      JSONObject t=create?db.newTrip(n):trip;
      Data.put(t,"name",n);
      Data.put(t,"store",ids.get(store.getSelectedItemPosition()));
      if(t==db.currentTrip())Data.put(db.state,"activeStore","");
      if(create)Data.put(db.state,"shoppingMode",false);
      if(!save()){db.state=previous;dialog.dismiss();render();return;}
      dialog.dismiss();
      if(create)setPage("Shopping");else render();
    }));
    dialog.show();
  }
  void chooseStore(){ArrayList<String> labels=new ArrayList<>();ArrayList<String> ids=new ArrayList<>();labels.add("All stores");ids.add("");for(JSONObject st:db.sortedStores()){labels.add(st.optString("name"));ids.add(st.optString("id"));}labels.add("+ New store");ids.add("__NEW__");new AlertDialog.Builder(this).setTitle("Show items for").setSingleChoiceItems(labels.toArray(new String[0]),ids.indexOf(active()),(d,w)->{d.dismiss();if(ids.get(w).equals("__NEW__"))newStore();else setActive(ids.get(w));}).setNegativeButton("Cancel",null).show();}
  void shareList(){StringBuilder b=new StringBuilder();for(JSONObject i:Data.list(db.items())){if(i.optBoolean("checked"))continue;b.append(itemName(i));String q=i.optString("quantity");if(!q.isEmpty())b.append(" (").append(q).append(")");b.append('\n');}if(b.length()==0){toast("No remaining items to share.");return;}startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,b.toString()),"Share shopping list"));}
  @Override public void onBackPressed(){if(!page.equals("Shopping"))setPage("Shopping");else super.onBackPressed();}
  void makeSearch(String hint){search=new EditText(this);search.setSingleLine(true);search.setTextSize(16);search.setTextColor(INK);search.setHint(hint);search.setHintTextColor(MUTED);pad(search,14,10,14,10);search.setBackground(bg(WHITE,12,LINE));search.setText(filter);add(top,search,48);gap(top,6);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int a,int b,int c){filter=s.toString();if(list!=null)renderList();}public void afterTextChanged(Editable e){}});}
  void composer(){
    LinearLayout dock=vertical();pad(dock,14,6,14,2);
    LinearLayout addRow=row();
    addRow.setBackground(bg(SOFT,30,LINE));pad(addRow,4,4,4,4);
    addRow.addView(action(R.drawable.ui_plus,"Paste or import",()->{
      new AlertDialog.Builder(this).setItems(new String[]{"Paste list","Import file"},(d,w)->{
        if(w==0)pasteList();else pickFile();
      }).show();
    },false));
    input=new AutoCompleteTextView(this);input.setThreshold(1);input.setTextSize(17);input.setTextColor(INK);input.setHint("Add an item…");input.setHintTextColor(MUTED);input.setSingleLine(true);input.setImeOptions(EditorInfo.IME_ACTION_DONE);pad(input,0,4,0,4);input.setBackground(null);input.setMinHeight(dp(48));
    ArrayList<String> opts=new ArrayList<>();for(JSONObject f:Data.list(db.foods()))opts.add(f.optString("name"));
    input.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,opts));input.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_DONE){addFromInput();return true;}return false;});addRow.addView(input,new LinearLayout.LayoutParams(0,dp(48),1));
    addRow.addView(action(R.drawable.ui_mic,"Dictate items",this::startVoice,false));
    addRow.addView(action(R.drawable.ui_send,"Add item",this::addFromInput,true));
    add(dock,addRow,-2);add(root,dock,-2);
  }
  void renderList(){if(list==null)return;list.removeAllViews();if(page.equals("Shopping"))showItems();else if(page.equals("Catalog"))showCatalog();else if(page.equals("Stores"))showStores();else showTrips();}
  String itemName(JSONObject i){JSONObject f=Data.byId(db.foods(),i.optString("food"));return f==null?"Unknown item":f.optString("name");}
  String itemCategory(JSONObject i){JSONObject f=Data.byId(db.foods(),i.optString("food"));return f==null?"Other":Categories.resolve(f.optString("category","Other"),f.optString("name"));}
  String join(String... v){StringJoiner j=new StringJoiner(" · ");for(String s:v)if(s!=null&&!s.trim().isEmpty())j.add(s);return j.toString();}
  void section(String h){TextView t=txt(h,16,MUTED,true);pad(t,2,13,2,6);add(list,t,-2);}
  boolean match(String hay){return filter.isEmpty()||Data.norm(hay).contains(Data.norm(filter));}
  int[] sectionColors(String c){
    switch(c){case Categories.PRODUCE:return new int[]{0xff426957,0xffe4efe8};case Categories.MEAT:return new int[]{0xff875659,0xfff4e9e8};case Categories.DAIRY:case Categories.FROZEN:return new int[]{0xff496987,0xffe6edf4};case Categories.PANTRY:return new int[]{0xff8c663c,0xfff4ecdd};case Categories.HOME:return new int[]{0xff716088,0xffeeeaf2};case Categories.DRINKS:return new int[]{0xff426957,0xffe4efe8};default:return new int[]{MUTED,0xffe8eeeb};}
  }
  void categoryHeader(String title){
    TextView t=txt(title.toUpperCase(Locale.getDefault()),12,sectionColors(title)[0],true);
    t.setLetterSpacing(.09f);
    pad(t,4,18,4,4);add(list,t,-2);
  }
  void showItems(){
    ArrayList<JSONObject> shown=new ArrayList<>();int pending=0,total=0;
    for(JSONObject i:Data.list(db.items())){
      if(!active().isEmpty()&&!i.optString("store").equals(active()))continue;
      total++;if(!i.optBoolean("checked"))pending++;
      if(mode()&&i.optBoolean("checked"))continue;shown.add(i);
    }
    if(progress!=null){
      progress.setMax(Math.max(total,1));progress.setProgress(total-pending);
      progress.setVisibility(total==0?View.GONE:View.VISIBLE);
    }
    if(summary!=null)summary.setText(pending+" left · "+(total-pending)+" checked"+(mode()&&total>pending?" · purchased hidden":""));
    if(shown.isEmpty()){gap(list,36);TextView empty=txt(total>0?"All done!":"Your shopping list is empty",21,INK,true);empty.setGravity(Gravity.CENTER);add(list,empty,-2);TextView help=txt(total>0?"Show purchased items in More options.":"Type below or tap + to paste a list.",15,MUTED,false);help.setGravity(Gravity.CENTER);pad(help,10,8,10,8);add(list,help,-2);return;}
    shown.sort(Comparator.comparing((JSONObject i)->i.optBoolean("checked")).thenComparingInt(i->Categories.rank(itemCategory(i))).thenComparing(this::itemCategory));
    String last="";for(JSONObject i:shown){String head=i.optBoolean("checked")?"Purchased":itemCategory(i);if(!head.equals(last)){categoryHeader(head);last=head;}itemCard(i);}
  }
  void itemCard(JSONObject i){
    boolean checked=i.optBoolean("checked");
    LinearLayout card=row();card.setMinimumHeight(dp(58));
    ImageView mark=new ImageView(this);
    mark.setBackground(bg(checked?ACCENT:WHITE,12,checked?0:0xffa6b2ae));
    if(checked){mark.setImageResource(R.drawable.ui_check);mark.setColorFilter(WHITE);pad(mark,3,3,3,3);}
    LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(dp(24),dp(24));
    mp.setMargins(dp(4),0,dp(14),0);card.addView(mark,mp);
    TextView label=txt(itemName(i),18,checked?MUTED:INK,false);
    pad(label,0,10,0,10);
    if(checked)label.setPaintFlags(label.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
    card.addView(label,new LinearLayout.LayoutParams(0,-2,1));
    String q=i.optString("quantity");
    if(!q.isEmpty()){
      TextView qty=badge(q,SOFT);qty.setMaxWidth(dp(86));card.addView(qty);
    }
    card.setContentDescription(itemName(i)+" "+q);
    card.setAccessibilityDelegate(new View.AccessibilityDelegate(){
      @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(v,info);
        info.setClassName(CheckBox.class.getName());info.setCheckable(true);info.setChecked(checked);
      }
    });
    card.setOnClickListener(v->{
      Data.put(i,"checked",!checked);if(!save())Data.put(i,"checked",checked);renderList();
    });
    card.setOnLongClickListener(v->{simpleEdit(i);return true;});
    card.addView(action(R.drawable.ui_more,"Edit "+itemName(i),()->simpleEdit(i),false));
    add(list,card,-2);
    View divider=new View(this);divider.setBackgroundColor(LINE);
    LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));line.leftMargin=dp(42);
    list.addView(divider,line);
  }
  void simpleEdit(JSONObject i){
    LinearLayout box=form();EditText name=field(box,"Item",itemName(i)),quantity=field(box,"Quantity",i.optString("quantity"));
    ArrayList<String> cats=new ArrayList<>(Categories.ORDER);for(String c:strings(db.categories()))if(!cats.contains(c)&&Categories.known(c).isEmpty())cats.add(c);String existing=itemCategory(i);if(!cats.contains(existing))cats.add(existing);
    Spinner cat=select(box,"Category",cats,existing);ArrayList<String> stores=names(db.stores());stores.add(0,"Unassigned");Spinner st=select(box,"Store (optional)",stores,db.storeName(i.optString("store")));
    add(box,button("More details",false,()->{AlertDialog parent=quickDialog;if(parent!=null)parent.dismiss();editItem(i);}),-2);
    AlertDialog d=new AlertDialog.Builder(this).setTitle("Edit item").setView(formScroll(box)).setNegativeButton("Cancel",null).setNeutralButton("Remove",null).setPositiveButton("Save",null).create();quickDialog=d;
    d.setOnShowListener(v->{d.getButton(-1).setOnClickListener(q->{String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("Enter an item");return;}JSONObject f=db.food(n);Data.put(i,"food",f.optString("id"));String category=cat.getSelectedItem().toString();Data.put(f,"category",category);Data.put(i,"quantity",quantity.getText().toString().trim());JSONObject store=Data.byName(db.stores(),st.getSelectedItem().toString());Data.put(i,"store",store==null?"":store.optString("id"));if(save()){d.dismiss();renderList();}});d.getButton(-3).setOnClickListener(q->{d.dismiss();removeItem(i);});});d.show();
  }
  AlertDialog quickDialog;
  ArrayList<String> names(JSONArray a){ArrayList<String> out=new ArrayList<>();for(JSONObject j:Data.list(a))out.add(j.optString("name"));return out;}
  ArrayList<String> strings(JSONArray a){ArrayList<String> out=new ArrayList<>();for(int i=0;i<a.length();i++)out.add(a.optString(i));return out;}
  void addFromInput(){
    if(input==null)return;String s=input.getText().toString().trim();if(s.isEmpty()){input.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);return;}
    if(voiceInput){voiceInput=false;List<VoiceParser.Command> commands=VoiceParser.parse(s,names(db.stores()));if(!commands.isEmpty()){applyCommands(commands);return;}}
    List<ListImport.Entry> entries=ListImport.parse(s,names(db.stores()));if(entries.isEmpty()){toast("No items recognized.");return;}for(ListImport.Entry e:entries){String st=e.store.isEmpty()?active():db.store(e.store).optString("id");db.addItem(e.name,e.quantity,st);}if(save()){input.setText("");hideKeyboard();renderList();}
  }
  void applyCommands(List<VoiceParser.Command> cmds){
    int changed=0,missing=0;for(VoiceParser.Command c:cmds){
      if(c.action==VoiceParser.Action.SWITCH){JSONObject st=Data.byName(db.stores(),c.name);if(st==null){missing++;continue;}Data.put(db.state,"activeStore",st.optString("id"));changed++;continue;}
      String sid=active();if(!c.store.isEmpty()){JSONObject st=Data.byName(db.stores(),c.store);if(st!=null)sid=st.optString("id");}
      if(c.action==VoiceParser.Action.ADD){db.addItem(c.name,c.quantity,sid);changed++;continue;}
      JSONObject f=db.findFood(c.name);ArrayList<JSONObject> hits=new ArrayList<>();if(f!=null){for(JSONObject i:Data.list(db.items()))if(i.optString("food").equals(f.optString("id"))&&(sid.isEmpty()||i.optString("store").equals(sid)))hits.add(i);}
      if(hits.size()!=1){missing++;continue;}JSONObject i=hits.get(0);
      if(c.action==VoiceParser.Action.REMOVE)Data.remove(db.items(),i.optString("id"));else Data.put(i,"checked",c.action==VoiceParser.Action.CHECK);changed++;
    }
    if(changed>0)save();if(input!=null)input.setText("");hideKeyboard();render();toast(changed+" change"+(changed==1?"":"s")+(missing>0?" · "+missing+" not matched uniquely":""));
  }
  void hideKeyboard(){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);root.clearFocus();}
  void startVoice(){
    if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){new AlertDialog.Builder(this).setTitle("Offline speech not available").setMessage("This phone does not currently expose an on-device Android recognizer. You can still dictate into the input using a local keyboard or Superwhisper configured with a local model. Shopping List never sends audio to a server.").setPositiveButton("OK",null).show();return;}
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},18);return;}
    if(listening){if(recognizer!=null)recognizer.stopListening();return;}
    try{if(recognizer!=null)recognizer.destroy();recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);}catch(Exception e){toast("On-device voice unavailable.");return;}
    final Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag()).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
    recognizer.setRecognitionListener(new RecognitionListener(){
      public void onReadyForSpeech(Bundle b){toast("Listening… speak your list.");}public void onBeginningOfSpeech(){}public void onRmsChanged(float f){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){listening=false;}public void onError(int error){listening=false;
        if(Build.VERSION.SDK_INT>=33&&(error==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE||error==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)){new AlertDialog.Builder(MainActivity.this).setTitle("Offline voice language").setMessage("Your local speech model isn't ready. Request the phone's language download, or use Superwhisper local dictation.").setPositiveButton("Download language",(d,w)->{try{recognizer.triggerModelDownload(intent);toast("Language model requested; try again when ready.");}catch(Exception e){toast("Download unavailable.");}}).setNegativeButton("Cancel",null).show();}
        else toast("Couldn't recognize speech. Try again or type.");
      }public void onResults(Bundle b){listening=false;ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(r!=null&&!r.isEmpty()&&input!=null){voiceInput=true;input.setText(r.get(0));input.setSelection(input.length());toast("Review the words and tap the arrow.");}}public void onPartialResults(Bundle b){}public void onEvent(int t,Bundle b){}
    });try{listening=true;recognizer.startListening(intent);}catch(Exception e){listening=false;toast("Could not start offline recognition.");}
  }
  @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);if(r==18&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)startVoice();else if(r==18)toast("Microphone denied; typing still works.");}
  @Override protected void onDestroy(){if(recognizer!=null){recognizer.cancel();recognizer.destroy();}super.onDestroy();}
  EditText field(LinearLayout box,String label,String value){TextView l=txt(label,13,MUTED,true);pad(l,0,8,0,3);add(box,l,-2);EditText e=new EditText(this);e.setTextSize(17);e.setTextColor(INK);e.setSingleLine(true);e.setText(value);pad(e,10,8,10,8);e.setBackground(bg(WHITE,9,LINE));add(box,e,48);return e;}
  Spinner select(LinearLayout box,String label,List<String> vals,String selected){TextView l=txt(label,13,MUTED,true);pad(l,0,8,0,3);add(box,l,-2);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,vals);s.setAdapter(a);int ix=vals.indexOf(selected);s.setSelection(Math.max(0,ix));add(box,s,48);return s;}
  LinearLayout form(){LinearLayout box=vertical();pad(box,20,4,20,8);return box;}
  ScrollView formScroll(LinearLayout box){ScrollView s=new ScrollView(this);s.addView(box);return s;}
  void editItem(JSONObject i){
    JSONObject f=Data.byId(db.foods(),i.optString("food"));LinearLayout box=form();EditText name=field(box,"Item name",itemName(i));EditText quantity=field(box,"Quantity",i.optString("quantity"));EditText brand=field(box,"Brand",i.optString("brand"));EditText variant=field(box,"Type / variant",i.optString("variant"));EditText price=field(box,"Target price",i.optString("price"));EditText notes=field(box,"Notes",i.optString("notes"));
    ArrayList<String> stores=names(db.stores());stores.add(0,"Unassigned");Spinner store=select(box,"Store",stores,db.storeName(i.optString("store")));CheckBox remember=new CheckBox(this);remember.setText("Remember brand, type and store for this food");add(box,remember,-2);
    AlertDialog d=new AlertDialog.Builder(this).setTitle(f==null?"Edit item":f.optString("name")).setView(formScroll(box)).setNegativeButton("Cancel",null).setNeutralButton("Remove",null).setPositiveButton("Save",(a,b)->{String n=store.getSelectedItem().toString();JSONObject st=Data.byName(db.stores(),n);String newName=name.getText().toString().trim();if(!newName.isEmpty()){JSONObject food=db.food(newName);Data.put(i,"food",food.optString("id"));}Data.put(i,"store",st==null?"":st.optString("id"));Data.put(i,"quantity",quantity.getText().toString().trim());Data.put(i,"brand",brand.getText().toString().trim());db.rememberBrand(i.optString("brand"));Data.put(i,"variant",variant.getText().toString().trim());Data.put(i,"price",price.getText().toString().trim());Data.put(i,"notes",notes.getText().toString().trim());if(remember.isChecked()){JSONObject dest=Data.byId(db.foods(),i.optString("food"));if(dest!=null){Data.put(dest,"store",i.optString("store"));Data.put(dest,"brand",i.optString("brand"));Data.put(dest,"variant",i.optString("variant"));}}save();render();}).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{d.dismiss();removeItem(i);}));d.show();
  }
  void removeItem(JSONObject i){new AlertDialog.Builder(this).setTitle("Remove "+itemName(i)+" from this trip?").setMessage("The reusable food stays in your catalog.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{Data.remove(db.items(),i.optString("id"));save();render();}).show();}
  void showCatalog(){
    add(list,button("+ New food",true,()->editFood(null)),-2);gap(list,8);ArrayList<JSONObject> f=new ArrayList<>(Data.list(db.foods()));f.sort(Comparator.comparing(x->x.optString("name").toLowerCase(Locale.ROOT)));
    for(JSONObject x:f){if(!match(join(x.optString("name"),x.optString("brand"),x.optString("aliases"),x.optString("category"),db.storeName(x.optString("store")),x.optString("notes"))))continue;LinearLayout card=row();card.setBackground(bg(WHITE,12,LINE));pad(card,12,6,8,6);
      LinearLayout info=vertical();add(info,txt(x.optString("name"),18,INK,true),-2);add(info,txt(join(x.optString("category"),x.optString("brand"),x.optString("store").isEmpty()?"":db.storeName(x.optString("store"))),13,MUTED,false),-2);card.addView(info,new LinearLayout.LayoutParams(0,-2,1));info.setOnClickListener(v->editFood(x));
      TextView edit=button("Edit",false,()->editFood(x));card.addView(edit);TextView add=button("+",true,()->{db.addItem(x.optString("name"),"",active());save();toast("Added "+x.optString("name"));});add.setContentDescription("Add "+x.optString("name")+" to current trip");card.addView(add);add(list,card,-2);gap(list,6);
    }
  }
  void editFood(JSONObject original){
    LinearLayout box=form();JSONObject x=original==null?Data.obj("name","","category","Other","brand","","variant","","store","","aliases","","notes",""):original;
    EditText name=field(box,"Food name",x.optString("name"));Spinner cat=select(box,"Category",strings(db.categories()),x.optString("category","Other"));EditText brand=field(box,"Preferred brand",x.optString("brand"));EditText variant=field(box,"Preferred type",x.optString("variant"));ArrayList<String> stores=names(db.stores());stores.add(0,"Unassigned");Spinner st=select(box,"Preferred store",stores,db.storeName(x.optString("store")));EditText aliases=field(box,"Aliases (comma separated)",x.optString("aliases"));EditText notes=field(box,"Notes",x.optString("notes"));
    AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(original==null?"New reusable food":"Edit reusable food").setView(formScroll(box)).setNegativeButton("Cancel",null).setPositiveButton("Save",null);
    if(original!=null)b.setNeutralButton("Delete forever",null);
    AlertDialog d=b.create();d.setOnShowListener(v->{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(q->{String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("Enter a name");return;}JSONObject dup=db.findFood(n);if(dup!=null&&dup!=original){name.setError("A food with this name or alias exists");return;}JSONObject dest=original==null?db.food(n):original;Data.put(dest,"name",n);Data.put(dest,"category",cat.getSelectedItem().toString());Data.put(dest,"brand",brand.getText().toString().trim());db.rememberBrand(dest.optString("brand"));Data.put(dest,"variant",variant.getText().toString().trim());JSONObject store=Data.byName(db.stores(),st.getSelectedItem().toString());Data.put(dest,"store",store==null?"":store.optString("id"));Data.put(dest,"aliases",aliases.getText().toString().trim());Data.put(dest,"notes",notes.getText().toString().trim());save();d.dismiss();render();});
      if(original!=null)d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(q->{if(db.foodInUse(original.optString("id"))){toast("This food belongs to an existing trip. Remove its trip items first.");return;}new AlertDialog.Builder(this).setTitle("Delete this food permanently?").setNegativeButton("Keep",null).setPositiveButton("Delete",(a,c)->{Data.remove(db.foods(),original.optString("id"));save();d.dismiss();render();}).show();});});d.show();
  }
  void newStore(){editStore(null);}
  void editStore(JSONObject s){LinearLayout box=form();EditText name=field(box,"Store name",s==null?"":s.optString("name"));EditText icon=field(box,"Optional icon",s==null?"":s.optString("icon"));EditText color=field(box,"Color (hex)",s==null?"#176C5B":s.optString("color"));EditText order=field(box,"Sort order",String.valueOf(s==null?db.stores().length():s.optInt("sort")));order.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);AlertDialog d=new AlertDialog.Builder(this).setTitle(s==null?"New store":"Edit store").setView(formScroll(box)).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(q->{String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("Enter a store");return;}JSONObject dup=Data.byName(db.stores(),n);if(dup!=null&&dup!=s){name.setError("This store already exists");return;}String co=color.getText().toString().trim();try{Color.parseColor(co);}catch(Exception e){color.setError("Use a valid hex color");return;}int sort;try{sort=Integer.parseInt(order.getText().toString());}catch(Exception e){order.setError("Enter a number");return;}JSONObject dest=s==null?db.store(n):s;Data.put(dest,"sort",sort);Data.put(dest,"name",n);Data.put(dest,"color",co);Data.put(dest,"icon",icon.getText().toString().trim());if(page.equals("Shopping"))Data.put(db.state,"activeStore",dest.optString("id"));save();d.dismiss();render();}));d.show();}
  void showStores(){add(list,button("+ New store",true,()->newStore()),-2);for(JSONObject s:db.sortedStores()){LinearLayout l=row();l.setBackground(bg(WHITE,10,LINE));pad(l,12,6,8,6);String icon=s.optString("icon");TextView t=txt(join(icon,s.optString("name")),18,INK,true);l.addView(t,new LinearLayout.LayoutParams(0,-2,1));l.addView(button("Edit",false,()->editStore(s)));add(list,l,-2);gap(list,5);}
    section("Categories");add(list,button("+ Add category",false,()->editString("Category",db.categories(),-1)),-2);for(int j=0;j<db.categories().length();j++){final int index=j;add(list,button(db.categories().optString(j),false,()->editString("Category",db.categories(),index)),-2);gap(list,3);}
    section("Brands");add(list,button("+ Add brand",false,()->editString("Brand",db.brands(),-1)),-2);for(int j=0;j<db.brands().length();j++){final int index=j;add(list,button(db.brands().optString(j),false,()->editString("Brand",db.brands(),index)),-2);gap(list,3);}
    section("Voice");add(list,txt("Local Android dictation or Superwhisper keyboard. Shopping List has no internet permission.",14,MUTED,false),-2);
  }
  void editString(String kind,JSONArray arr,int index){String old=index<0?"":arr.optString(index);LinearLayout box=form();EditText e=field(box,kind,old);AlertDialog d=new AlertDialog.Builder(this).setTitle((index<0?"New ":"Edit ")+kind.toLowerCase(Locale.ROOT)).setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(q->{String n=e.getText().toString().trim();if(n.isEmpty()){e.setError("Enter a name");return;}for(int j=0;j<arr.length();j++)if(j!=index&&arr.optString(j).equalsIgnoreCase(n)){e.setError("Already exists");return;}try{if(index<0)arr.put(n);else arr.put(index,n);}catch(JSONException ex){toast("Couldn't save");return;}if(index>=0){String key=kind.equals("Category")?"category":"brand";for(JSONObject f:Data.list(db.foods()))if(f.optString(key).equals(old))Data.put(f,key,n);if(kind.equals("Brand"))for(JSONObject t:Data.list(db.trips()))for(JSONObject it:Data.list(Data.arr(t,"items")))if(it.optString("brand").equals(old))Data.put(it,"brand",n);}save();d.dismiss();render();}));d.show();}
  void showTrips(){add(list,button("+ New list",true,this::newList),-2);gap(list,8);List<JSONObject> trips=Data.list(db.trips());Collections.reverse(trips);for(JSONObject t:trips){String tid=t.optString("id");int p=0;for(JSONObject i:Data.list(Data.arr(t,"items")))if(!i.optBoolean("checked"))p++;boolean current=tid.equals(db.currentTrip().optString("id"));LinearLayout card=row();card.setBackground(bg(WHITE,12,LINE));pad(card,12,7,10,7);LinearLayout info=vertical();if(!db.listName(t).isEmpty())add(info,txt(db.listName(t),18,INK,true),-2);badges(info,t);add(info,txt(p+" left · "+Data.arr(t,"items").length()+" items"+(current?" · Active":""),13,MUTED,false),-2);card.addView(info,new LinearLayout.LayoutParams(0,-2,1));card.addView(button("Open",current,()->{Data.put(db.state,"trip",tid);Data.put(db.state,"activeStore","");save();setPage("Shopping");}));card.addView(action(R.drawable.ui_edit,"Edit list",()->editList(t),false));add(list,card,-2);gap(list,6);}}
}

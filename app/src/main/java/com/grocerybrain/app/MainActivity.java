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
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

public final class MainActivity extends Activity {
  final int BG=0xfff5f8f6, WHITE=0xffffffff, INK=0xff172c27, MUTED=0xff53665e, ACCENT=0xff176c5b, LINE=0xffdce5df;
  Data db; String page="Shopping", filter=""; boolean onlyActive=false; LinearLayout root, list, nav, top; AutoCompleteTextView input; EditText search; TextView summary; SpeechRecognizer recognizer; boolean listening=false;
  static final int PICK_LIST=41,PICK_PHOTO=42,TAKE_PHOTO=43;
  Uri cameraUri; File cameraFile;
  int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
  @Override public void onCreate(Bundle b){super.onCreate(b);try{db=new Data(new Data.LocalRepository(this));}catch(Exception e){new AlertDialog.Builder(this).setTitle("Your saved list could not be opened").setMessage("GroceryBrain will not overwrite your existing data. Close the app and try again.").setPositiveButton("Close",(d,w)->finish()).setCancelable(false).show();return;}if(b!=null&&b.getString("cameraFile")!=null){cameraFile=new File(b.getString("cameraFile"));cameraUri=FileProvider.getUriForFile(this,getPackageName()+".scanfiles",cameraFile);}
    render();if(b==null)receive(getIntent());}
  @Override public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receive(i);}
  void receive(Intent i){
    if(i==null||db==null||!Intent.ACTION_SEND.equals(i.getAction()))return;
    String type=i.getType();Uri uri=i.getParcelableExtra(Intent.EXTRA_STREAM);
    if(uri!=null&&type!=null&&type.startsWith("image/")){scanImage(uri,false);return;}
    if(uri!=null){readList(uri);return;}
    String value=i.getStringExtra(Intent.EXTRA_TEXT);
    if(value!=null&&!value.trim().isEmpty())reviewImport(value);
  }
  @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(cameraFile!=null)b.putString("cameraFile",cameraFile.getAbsolutePath());}
  void importMenu(){
    new AlertDialog.Builder(this).setTitle("Import shopping list")
      .setItems(new String[]{"Scan paper with camera","Choose a photo","Choose CSV or text file","Paste or type a list"},(d,which)->{
        if(which==0)takePhoto();else if(which==1)pickFile(PICK_PHOTO,"image/*");else if(which==2)pickFile(PICK_LIST,"*/*");else reviewImport("");
      }).show();
  }
  void pickFile(int request,String type){
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type);
    if(request==PICK_LIST)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/plain","text/csv","text/tab-separated-values","application/csv","application/vnd.ms-excel"});
    try{startActivityForResult(i,request);}catch(ActivityNotFoundException e){toast("No compatible file picker found.");}
  }
  void takePhoto(){
    try{
      File dir=new File(getCacheDir(),"scans");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Camera cache unavailable");
      cameraFile=File.createTempFile("paper-",".jpg",dir);
      cameraUri=FileProvider.getUriForFile(this,getPackageName()+".scanfiles",cameraFile);
      Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,cameraUri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
      i.setClipData(ClipData.newRawUri("Paper scan",cameraUri));
      startActivityForResult(i,TAKE_PHOTO);
    }catch(Exception e){clearCamera();toast("Camera unavailable. You can choose a photo instead.");}
  }
  void clearCamera(){if(cameraUri!=null)revokeUriPermission(cameraUri,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);if(cameraFile!=null)cameraFile.delete();cameraFile=null;cameraUri=null;}
  @Override protected void onActivityResult(int req,int result,Intent data){
    super.onActivityResult(req,result,data);if(db==null)return;
    if(req==TAKE_PHOTO){if(result==RESULT_OK&&cameraUri!=null)scanImage(cameraUri,true);else clearCamera();return;}
    if(result!=RESULT_OK||data==null||data.getData()==null)return;
    if(req==PICK_PHOTO)scanImage(data.getData(),false);else if(req==PICK_LIST)readList(data.getData());
  }
  void readList(Uri uri){
    try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
      if(in==null)throw new IOException("File unavailable");byte[] buf=new byte[8192];int n;
      while((n=in.read(buf))!=-1){if(out.size()+n>1024*1024)throw new IOException("List is larger than 1 MB");out.write(buf,0,n);}
      String t=new String(out.toByteArray(),StandardCharsets.UTF_8);if(t.indexOf(0)>=0)throw new IOException("Use a CSV or plain text file");
      reviewImport(t);
    }catch(Exception e){toast("Could not read file. Choose a UTF-8 CSV or text file up to 1 MB.");}
  }
  void scanImage(Uri uri,boolean temporary){
    final TextRecognizer scanner=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    final ProgressDialog progress=new ProgressDialog(this);progress.setMessage("Reading paper on this device…");progress.setCancelable(false);progress.show();
    try{
      InputImage image=InputImage.fromFilePath(this,uri);
      scanner.process(image).addOnSuccessListener(result->{if(isFinishing()||isDestroyed())return;String words=result.getText();if(words.trim().isEmpty())toast("No text recognized. Try a sharper photo.");else reviewImport(words);})
        .addOnFailureListener(e->{if(!isFinishing()&&!isDestroyed())toast("Couldn't read that photo. Try again or paste the list.");})
        .addOnCompleteListener(t->{scanner.close();if(progress.isShowing()&&!isDestroyed())progress.dismiss();if(temporary)clearCamera();});
    }catch(Exception e){scanner.close();progress.dismiss();if(temporary)clearCamera();toast("Couldn't open that photo.");}
  }
  void reviewImport(String text){
    if(db==null)return;
    LinearLayout box=form();add(box,txt("Review or correct the text. Use one item per line, or CSV with Item, Quantity, Store, Purchased, Notes.",14,MUTED,false),-2);
    EditText entry=new EditText(this);entry.setTextColor(INK);entry.setTextSize(16);entry.setGravity(Gravity.TOP);entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);entry.setMinLines(7);entry.setMaxLines(12);entry.setHint("Milk\n2 eggs\nBread");entry.setText(text);add(box,entry,-2);
    AlertDialog edit=new AlertDialog.Builder(this).setTitle("Review import text").setView(formScroll(box)).setNegativeButton("Cancel",null).setPositiveButton("Preview",null).create();
    edit.setOnShowListener(v->edit.getButton(-1).setOnClickListener(q->{
      try{
        List<ListImport.Entry> items=ListImport.parse(entry.getText().toString(),names(db.stores()));if(items.isEmpty()){entry.setError("No items found");return;}
        edit.dismiss();previewImport(items,entry.getText().toString());
      }catch(IllegalArgumentException ex){entry.setError(ex.getMessage());}
    }));edit.show();
  }
  void previewImport(List<ListImport.Entry> entries,String raw){
    LinearLayout box=form();String trip=db.currentTrip().optString("name");
    add(box,txt("Add "+entries.size()+" item(s) to "+trip+". Existing items stay; exact duplicates are skipped."+(active().isEmpty()?"":" Unassigned rows use "+db.storeName(active())+" unless creating a new trip."),14,MUTED,false),-2);
    CheckBox newTrip=new CheckBox(this);newTrip.setText("Create a new shopping trip instead");add(box,newTrip,-2);
    StringBuilder preview=new StringBuilder();for(ListImport.Entry e:entries)preview.append(e).append('\n');
    add(box,txt(preview.toString(),16,INK,false),-2);
    new AlertDialog.Builder(this).setTitle("Confirm shopping list").setView(formScroll(box)).setNegativeButton("Cancel",null).setNeutralButton("Edit text",(d,w)->reviewImport(raw)).setPositiveButton("Import",(d,w)->{
      JSONObject before;try{before=new JSONObject(db.state.toString());}catch(JSONException e){toast("Couldn't prepare import. Try again.");return;}
      try{
        if(newTrip.isChecked())db.newTrip("Imported list");
        int added=db.importEntries(entries,newTrip.isChecked()?"":active());Data.put(db.state,"activeStore","");Data.put(db.state,"shoppingMode",false);db.save();setPage("Shopping");toast("Imported "+added+" item(s) · "+(entries.size()-added)+" duplicate(s) skipped");
      }catch(Exception e){db.state=before;toast("Couldn't save the imported list. Free space and retry.");reviewImport(raw);}
    }).show();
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
  void render(){
    if(db==null)return;String oldInput=input==null?"":input.getText().toString();input=null;
    root=vertical();root.setBackgroundColor(BG);
    // Android 15+ edge-to-edge: apply system and keyboard insets to content.
    root.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets bars;if(Build.VERSION.SDK_INT>=30){bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());android.graphics.Insets ime=in.getInsets(WindowInsets.Type.ime());v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));}else{v.setPadding(0,in.getSystemWindowInsetTop(),0,in.getSystemWindowInsetBottom());}return in;});
    setContentView(root);root.requestApplyInsets();
    getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    if(mode()&&page.equals("Shopping"))getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    top=vertical();pad(top,16,10,16,8);add(root,top,-2);
    LinearLayout title=row();LinearLayout words=vertical();add(words,txt("GroceryBrain",28,INK,true),-2);add(words,txt("PRIVATE  •  OFFLINE",10,MUTED,true),-2);title.addView(words,new LinearLayout.LayoutParams(0,-2,1));
    TextView manage=button(page.equals("Shopping")?"Trips":"List",false,()->setPage(page.equals("Shopping")?"Trips":"Shopping"));title.addView(manage);add(top,title,-2);gap(top,10);
    if(page.equals("Shopping")){shoppingHeader();if(!oldInput.isEmpty()&&input!=null)input.setText(oldInput);}
    else if(page.equals("Catalog")){add(top,txt("Reusable foods",21,INK,true),-2);makeSearch("Find a food, brand or alias");}
    else if(page.equals("Stores"))add(top,txt("Stores, categories & brands",21,INK,true),-2);
    else add(top,txt("Shopping trips",21,INK,true),-2);
    ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);list=vertical();pad(list,16,2,16,16);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    nav=row();pad(nav,8,6,8,8);nav.setBackgroundColor(BG);for(String n:new String[]{"Shopping","Catalog","Stores","Trips"})weight(nav,chip(n,page.equals(n),()->setPage(n)),1);add(root,nav,-2);
    renderList();
  }
  void makeSearch(String hint){search=new EditText(this);search.setSingleLine(true);search.setTextSize(16);search.setTextColor(INK);search.setHint(hint);search.setHintTextColor(MUTED);pad(search,14,10,14,10);search.setBackground(bg(WHITE,12,LINE));search.setText(filter);add(top,search,48);gap(top,6);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int a,int b,int c){filter=s.toString();if(list!=null)renderList();}public void afterTextChanged(Editable e){}});}
  void shoppingHeader(){
    JSONObject trip=db.currentTrip();LinearLayout line=row();TextView t=txt(trip.optString("name"),20,INK,true);line.addView(t,new LinearLayout.LayoutParams(0,-2,1));
    TextView m=button(mode()?"Done shopping":"Shopping mode",mode(),()->{Data.put(db.state,"shoppingMode",!mode());save();render();});line.addView(m);add(top,line,-2);gap(top,7);
    summary=txt("",14,MUTED,true);add(top,summary,-2);gap(top,8);
    HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);LinearLayout ss=row();
    String current=active();TextView all=chip("All stores",current.isEmpty(),()->{onlyActive=false;setActive("");});ss.addView(all);for(JSONObject store:db.sortedStores()){String id=store.optString("id");TextView c=chip((store.optString("icon").isEmpty()?"":store.optString("icon")+" ")+store.optString("name"),id.equals(current),()->{onlyActive=true;setActive(id);});try{if(id.equals(current))c.setBackground(bg(Color.parseColor(store.optString("color")),12,0));}catch(Exception ignored){}LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(6),0,0,0);ss.addView(c,p);}TextView plus=chip("+ Store",false,()->newStore());ss.addView(plus);hs.addView(ss);add(top,hs,-2);gap(top,9);
    if(!mode()){
      LinearLayout addRow=row();input=new AutoCompleteTextView(this);input.setThreshold(1);input.setTextSize(17);input.setTextColor(INK);input.setHint("Add milk, two eggs…");input.setHintTextColor(MUTED);input.setSingleLine(false);input.setMaxLines(3);input.setImeOptions(EditorInfo.IME_ACTION_DONE);pad(input,14,10,14,10);input.setBackground(bg(WHITE,14,LINE));input.setMinHeight(dp(56));
      ArrayList<String> opts=new ArrayList<>();for(JSONObject f:Data.list(db.foods())){opts.add(f.optString("name"));for(String alias:f.optString("aliases").split("[,;]"))if(!alias.trim().isEmpty())opts.add(alias.trim());}
      input.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,opts));input.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_DONE){addFromInput();return true;}return false;});addRow.addView(input,new LinearLayout.LayoutParams(0,-2,1));
      TextView mic=button("🎙",false,()->startVoice());mic.setContentDescription("Dictate shopping items");LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(54),dp(56));pp.setMargins(dp(6),0,dp(6),0);addRow.addView(mic,pp);
      TextView a=button("Add",true,()->addFromInput());addRow.addView(a,new LinearLayout.LayoutParams(dp(62),dp(56)));add(top,addRow,-2);gap(top,8);
      LinearLayout importRow=row();TextView assist=txt("Say or type a list.",12,MUTED,false);importRow.addView(assist,new LinearLayout.LayoutParams(0,-2,1));importRow.addView(button("Import / Scan",false,()->importMenu()));add(top,importRow,-2);gap(top,8);makeSearch("Search list");
    }
  }
  void renderList(){if(list==null)return;list.removeAllViews();if(page.equals("Shopping"))showItems();else if(page.equals("Catalog"))showCatalog();else if(page.equals("Stores"))showStores();else showTrips();}
  String itemName(JSONObject i){JSONObject f=Data.byId(db.foods(),i.optString("food"));return f==null?"Unknown item":f.optString("name");}
  String itemCategory(JSONObject i){JSONObject f=Data.byId(db.foods(),i.optString("food"));return f==null?"Other":f.optString("category","Other");}
  String join(String... v){StringJoiner j=new StringJoiner(" · ");for(String s:v)if(s!=null&&!s.trim().isEmpty())j.add(s);return j.toString();}
  void section(String h){TextView t=txt(h,16,MUTED,true);pad(t,2,13,2,6);add(list,t,-2);}
  boolean match(String hay){return filter.isEmpty()||Data.norm(hay).contains(Data.norm(filter));}
  void showItems(){
    ArrayList<JSONObject> shown=new ArrayList<>();int pending=0,total=0;
    for(JSONObject i:Data.list(db.items())){
      if(!active().isEmpty()&&!i.optString("store").equals(active()))continue;
      total++;if(!i.optBoolean("checked"))pending++;
      JSONObject f=Data.byId(db.foods(),i.optString("food"));
      if(!match(join(itemName(i),i.optString("brand"),i.optString("variant"),db.storeName(i.optString("store")),i.optString("notes"),f==null?"":f.optString("aliases"),itemCategory(i))))continue;
      if(mode()&&i.optBoolean("checked"))continue;shown.add(i);
    }
    if(summary!=null)summary.setText(pending+" left  ·  "+(total-pending)+" purchased"+(active().isEmpty()?"":"  ·  "+db.storeName(active())));
    if(shown.isEmpty()){gap(list,24);TextView empty=txt(pending==0&&total>0?"All done!":"Nothing on this list yet",20,INK,true);empty.setGravity(Gravity.CENTER);add(list,empty,-2);TextView help=txt(mode()?"Tap Done shopping to edit or review.":"Type, dictate, import a file or scan a paper list.",14,MUTED,false);help.setGravity(Gravity.CENTER);pad(help,10,8,10,8);add(list,help,-2);if(!mode()&&total==0){gap(list,12);add(list,button("Browse reusable foods",false,()->setPage("Catalog")),-2);}return;}
    shown.sort(Comparator.comparing((JSONObject i)->i.optBoolean("checked")).thenComparing(i->db.storeName(i.optString("store"))).thenComparing(this::itemCategory).thenComparing(i->itemName(i).toLowerCase(Locale.ROOT)));
    String last="";for(JSONObject i:shown){String head=(i.optBoolean("checked")?"Purchased  •  ":"")+db.storeName(i.optString("store"))+(mode()?"":"  /  "+itemCategory(i));if(!head.equals(last)){section(head);last=head;}itemCard(i);}
  }
  void itemCard(JSONObject i){
    boolean checked=i.optBoolean("checked");LinearLayout card=row();card.setBackground(bg(WHITE,12,LINE));pad(card,8,6,8,6);card.setMinimumHeight(dp(mode()?74:63));
    CheckBox cb=new CheckBox(this);cb.setButtonTintList(ColorStateList.valueOf(ACCENT));cb.setChecked(checked);cb.setContentDescription("Mark "+itemName(i)+(checked?" needed":" purchased"));card.addView(cb,new LinearLayout.LayoutParams(dp(50),dp(54)));
    LinearLayout content=vertical();TextView label=txt(itemName(i),mode()?23:19,checked?MUTED:INK,true);if(checked)label.setPaintFlags(label.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);add(content,label,-2);
    String detail=join(i.optString("quantity"),i.optString("brand"),i.optString("variant"),i.optString("price").isEmpty()?"":"Target "+i.optString("price"),i.optString("notes"));if(!detail.isEmpty()){TextView sub=txt(detail,14,MUTED,false);add(content,sub,-2);}card.addView(content,new LinearLayout.LayoutParams(0,-2,1));
    Runnable toggle=()->{Data.put(i,"checked",!i.optBoolean("checked"));save();renderList();};cb.setOnClickListener(v->toggle.run());content.setOnClickListener(v->{if(mode())toggle.run();else editItem(i);});
    if(!mode()){TextView edit=button("Edit",false,()->editItem(i));card.addView(edit);}
    add(list,card,-2);gap(list,6);
  }
  ArrayList<String> names(JSONArray a){ArrayList<String> out=new ArrayList<>();for(JSONObject j:Data.list(a))out.add(j.optString("name"));return out;}
  ArrayList<String> strings(JSONArray a){ArrayList<String> out=new ArrayList<>();for(int i=0;i<a.length();i++)out.add(a.optString(i));return out;}
  void addFromInput(){
    if(input==null)return;String s=input.getText().toString().trim();if(s.isEmpty()){toast("Enter an item first.");return;}
    List<VoiceParser.Command> cmds=VoiceParser.parse(s,names(db.stores()));if(cmds.isEmpty()){toast("No items recognized.");return;}
    applyCommands(cmds);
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
    if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){new AlertDialog.Builder(this).setTitle("Offline speech not available").setMessage("This phone does not currently expose an on-device Android recognizer. You can still dictate into the input using a local keyboard or Superwhisper configured with a local model. GroceryBrain never sends audio to a server.").setPositiveButton("OK",null).show();return;}
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},18);return;}
    if(listening){if(recognizer!=null)recognizer.stopListening();return;}
    try{if(recognizer!=null)recognizer.destroy();recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);}catch(Exception e){toast("On-device voice unavailable.");return;}
    final Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag()).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
    recognizer.setRecognitionListener(new RecognitionListener(){
      public void onReadyForSpeech(Bundle b){toast("Listening… speak your list.");}public void onBeginningOfSpeech(){}public void onRmsChanged(float f){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){listening=false;}public void onError(int error){listening=false;
        if(Build.VERSION.SDK_INT>=33&&(error==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE||error==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)){new AlertDialog.Builder(MainActivity.this).setTitle("Offline voice language").setMessage("Your local speech model isn't ready. Request the phone's language download, or use Superwhisper local dictation.").setPositiveButton("Download language",(d,w)->{try{recognizer.triggerModelDownload(intent);toast("Language model requested; try again when ready.");}catch(Exception e){toast("Download unavailable.");}}).setNegativeButton("Cancel",null).show();}
        else toast("Couldn't recognize speech. Try again or type.");
      }public void onResults(Bundle b){listening=false;ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(r!=null&&!r.isEmpty()&&input!=null){input.setText(r.get(0));input.setSelection(input.length());toast("Review the words and tap Add.");}}public void onPartialResults(Bundle b){}public void onEvent(int t,Bundle b){}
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
    section("Voice");add(list,txt("Local Android dictation or Superwhisper keyboard. GroceryBrain has no internet permission.",14,MUTED,false),-2);
  }
  void editString(String kind,JSONArray arr,int index){String old=index<0?"":arr.optString(index);LinearLayout box=form();EditText e=field(box,kind,old);AlertDialog d=new AlertDialog.Builder(this).setTitle((index<0?"New ":"Edit ")+kind.toLowerCase(Locale.ROOT)).setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(q->{String n=e.getText().toString().trim();if(n.isEmpty()){e.setError("Enter a name");return;}for(int j=0;j<arr.length();j++)if(j!=index&&arr.optString(j).equalsIgnoreCase(n)){e.setError("Already exists");return;}try{if(index<0)arr.put(n);else arr.put(index,n);}catch(JSONException ex){toast("Couldn't save");return;}if(index>=0){String key=kind.equals("Category")?"category":"brand";for(JSONObject f:Data.list(db.foods()))if(f.optString(key).equals(old))Data.put(f,key,n);if(kind.equals("Brand"))for(JSONObject t:Data.list(db.trips()))for(JSONObject it:Data.list(Data.arr(t,"items")))if(it.optString("brand").equals(old))Data.put(it,"brand",n);}save();d.dismiss();render();}));d.show();}
  void showTrips(){add(list,button("+ New shopping trip",true,()->{LinearLayout box=form();EditText n=field(box,"Trip name","");AlertDialog d=new AlertDialog.Builder(this).setTitle("New shopping trip").setView(box).setPositiveButton("Create",null).setNegativeButton("Cancel",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(q->{String name=n.getText().toString().trim();if(name.isEmpty()){n.setError("Enter a trip name");return;}db.newTrip(name);Data.put(db.state,"activeStore","");Data.put(db.state,"shoppingMode",false);save();d.dismiss();setPage("Shopping");}));d.show();}),-2);gap(list,8);List<JSONObject> trips=Data.list(db.trips());Collections.reverse(trips);for(JSONObject t:trips){String tid=t.optString("id");int p=0;for(JSONObject i:Data.list(Data.arr(t,"items")))if(!i.optBoolean("checked"))p++;boolean current=tid.equals(db.currentTrip().optString("id"));LinearLayout card=row();card.setBackground(bg(WHITE,12,LINE));pad(card,12,7,10,7);LinearLayout info=vertical();add(info,txt(t.optString("name"),18,INK,true),-2);add(info,txt(p+" left · "+Data.arr(t,"items").length()+" items"+(current?" · Active":""),13,MUTED,false),-2);card.addView(info,new LinearLayout.LayoutParams(0,-2,1));card.addView(button("Open",current,()->{Data.put(db.state,"trip",tid);Data.put(db.state,"activeStore","");save();setPage("Shopping");}));card.addView(button("Rename",false,()->renameTrip(t)));add(list,card,-2);gap(list,6);}}
  void renameTrip(JSONObject t){LinearLayout box=form();EditText n=field(box,"Trip name",t.optString("name"));AlertDialog d=new AlertDialog.Builder(this).setTitle("Rename trip").setView(box).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(q->{String name=n.getText().toString().trim();if(name.isEmpty()){n.setError("Enter a name");return;}Data.put(t,"name",name);save();d.dismiss();render();}));d.show();}
}

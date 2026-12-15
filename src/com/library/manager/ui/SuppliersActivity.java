package com.library.manager.ui;
import android.app.AlertDialog;
import android.os.Bundle;
import android.database.Cursor;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.widget.*;
import android.text.InputType;
import android.util.Log;
import com.library.manager.R;
import com.library.manager.service.SupplierStore;
public class SuppliersActivity extends LocalizedActivity {
 private SupplierStore store;
 private LinearLayout rows;
 private TextView count;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @Override public void onCreate(Bundle state){super.onCreate(state);setTitle(R.string.suppliers);setContentView(R.layout.activity_suppliers);rows=(LinearLayout)findViewById(R.id.supplier_rows);count=(TextView)findViewById(R.id.supplier_count);findViewById(R.id.supplier_back).setOnClickListener(new View.OnClickListener(){public void onClick(View v){finish();}});final View add=findViewById(R.id.supplier_add);add.setOnClickListener(new View.OnClickListener(){public void onClick(View v){edit(0,"");}});try{store=new SupplierStore(this);refresh();}catch(Exception e){add.setEnabled(false);error(e);}}
 private void error(Exception e){Log.e("LibraryManager","Supplier operation failed",e);Toast.makeText(this,R.string.supplier_error,Toast.LENGTH_LONG).show();}
 private ImageButton action(int icon,int label){ImageButton b=new ImageButton(this);b.setImageResource(icon);b.setScaleType(ImageView.ScaleType.CENTER);b.setBackgroundResource(android.R.drawable.list_selector_background);b.setContentDescription(getString(label));b.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));return b;}
 private static final int[] AVATAR_COLORS={0xff347bb5,0xff368b69,0xffb56b20,0xff8b65ad,0xffb34d68,0xff287d83,0xff5368a5,0xff936348};
 private TextView avatar(long id,String name){
  TextView a=new TextView(this);
  String label=name==null?"":name.trim();
  a.setText(label.length()==0?"?":label.substring(0,label.offsetByCodePoints(0,1)));
  a.setTextColor(0xffffffff);a.setTextSize(18);a.setGravity(Gravity.CENTER);
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
  bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
  bg.setColor(AVATAR_COLORS[new java.util.Random(id ^ 0x5DEECE66DL).nextInt(AVATAR_COLORS.length)]);
  a.setBackground(bg);a.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(36));lp.rightMargin=dp(8);a.setLayoutParams(lp);return a;
 }
 private void refresh(){Cursor c=store.list();try{rows.removeAllViews();count.setText(getString(R.string.supplier_count,c.getCount()));int i=0;while(c.moveToNext()){final long id=c.getLong(0);final String name=c.getString(1);LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),0,0,0);row.setBackgroundColor(0xffffffff);TextView t=new TextView(this);i++;row.addView(avatar(id,name));t.setText(name);t.setTextSize(16);t.setTextColor(0xff263b50);row.addView(t,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));ImageButton edit=action(R.drawable.ic_supplier_edit,R.string.supplier_edit);edit.setOnClickListener(new View.OnClickListener(){public void onClick(View v){edit(id,name);}});row.addView(edit);ImageButton del=action(R.drawable.ic_supplier_delete,R.string.supplier_delete);del.setOnClickListener(new View.OnClickListener(){public void onClick(View v){confirm(id,name);}});row.addView(del);rows.addView(row);View line=new View(this);line.setBackgroundColor(0xffd5d9de);rows.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}if(i==0){TextView empty=new TextView(this);empty.setText(R.string.supplier_empty);empty.setPadding(dp(12),dp(12),dp(12),dp(12));rows.addView(empty);}}finally{c.close();}}
 private void edit(final long id,String name){final EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_TEXT);input.setHint(R.string.supplier_name);input.setText(name);input.setSelection(input.length());final AlertDialog d=new AlertDialog.Builder(this).setTitle(id==0?R.string.supplier_add:R.string.supplier_edit).setView(input).setNegativeButton(android.R.string.cancel,null).setPositiveButton(R.string.save,null).create();d.show();d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){String s=input.getText().toString().trim();if(s.length()==0){input.setError(getString(R.string.supplier_required));return;}try{store.save(id,s);d.dismiss();refresh();}catch(Exception e){error(e);}}});}
 private void confirm(final long id,String name){new AlertDialog.Builder(this).setTitle(R.string.supplier_delete).setMessage(getString(R.string.supplier_confirm,name)).setNegativeButton(android.R.string.cancel,null).setPositiveButton(R.string.supplier_delete,new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int which){try{if(!store.remove(id)){new AlertDialog.Builder(SuppliersActivity.this).setMessage(R.string.supplier_has_stock).setPositiveButton(android.R.string.ok,null).show();}else refresh();}catch(Exception e){error(e);}}}).show();}
}

package com.n1t0s.ntshub;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

public final class MainActivity extends Activity {
    private static final int BASE=0xff101115, TEXT=0xfff4f4f7, MUTED=0xffb7bac5;
    private static final int[] ACCENT={0xffc2a9ff,0xffa0e9b4,0xffffb792};
    private static final String[] TITLE={"NTS Hub","Deadlock","GTA VI"};
    private final FrameLayout[] panes=new FrameLayout[3];
    private final WebView[] web=new WebView[3];
    private final View[] errors=new View[3];
    private final ProgressBar[] progress=new ProgressBar[3];
    private final String[] last=new String[3];
    private LinearLayout root;
    private FrameLayout content, fullscreen;
    private TextView title;
    private View video;
    private WebView offlineHome;
    private static final String LOCAL_HUB="https://appassets.androidplatform.net";
    private WebChromeClient.CustomViewCallback videoCallback;
    private int active=Routes.HOME, beforeFullscreen;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);
        if (state!=null){
            for(int i=0;i<last.length;i++){
                final String path=state.getString("url"+i);
                if(Routes.classify(path)==i&&!Routes.isGtaTransit(path)) last[i]=path;
            }
        }
        setup();
        if(Build.VERSION.SDK_INT>=33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::back);
        int target=state==null?Routes.HOME:state.getInt("tab",Routes.HOME);
        showTab(target>=0&&target<web.length?target:Routes.HOME,null);
        if(state==null)ReleaseUpdates.check(this,false);
    }

    private int dp(float p){return Math.round(p*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView label(String t,int size,int color){
        TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);return v;
    }
    private GradientDrawable shape(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;
    }
    private RippleDrawable tap(int bg){
        return new RippleDrawable(ColorStateList.valueOf(0x33c2a9ff),shape(bg),shape(Color.WHITE));
    }
    private TextView action(String glyph,String description){
        TextView v=label(glyph,22,MUTED);v.setGravity(Gravity.CENTER);v.setContentDescription(description);
        v.setFocusable(true);v.setBackground(tap(0xff1a1923));return v;
    }
    private void setup(){
        FrameLayout surface=new FrameLayout(this);surface.setBackgroundColor(BASE);
        root=column();root.setBackgroundColor(BASE);surface.addView(root,new FrameLayout.LayoutParams(-1,-1));
        fullscreen=new FrameLayout(this);fullscreen.setBackgroundColor(Color.BLACK);
        fullscreen.setVisibility(View.GONE);surface.addView(fullscreen,new FrameLayout.LayoutParams(-1,-1));
        setContentView(surface);

        LinearLayout appBar=new LinearLayout(this);appBar.setGravity(Gravity.CENTER_VERTICAL);
        appBar.setPadding(dp(12),0,dp(9),0);root.addView(appBar,new LinearLayout.LayoutParams(-1,dp(54)));
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.ic_hub);
        mark.setContentDescription("NTS Hub");mark.setBackground(tap(BASE));mark.setFocusable(true);
        mark.setPadding(dp(4),dp(4),dp(4),dp(4));
        mark.setOnClickListener(v->showTab(Routes.HOME,null));
        appBar.addView(mark,new LinearLayout.LayoutParams(dp(46),dp(46)));
        title=label(TITLE[0],17,TEXT);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        title.setPadding(dp(8),0,0,0);appBar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView refresh=action("↻","Обновить");refresh.setOnClickListener(v->reload());
        appBar.addView(refresh,new LinearLayout.LayoutParams(dp(46),dp(46)));
        TextView menu=action("⋮","Разделы и действия");menu.setOnClickListener(v->menu(v));
        LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(dp(46),dp(46));mp.leftMargin=dp(4);appBar.addView(menu,mp);

        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        if(Build.VERSION.SDK_INT>=30)surface.setOnApplyWindowInsetsListener((v,insets)->{
            Insets edges=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            Insets keyboard=insets.getInsets(WindowInsets.Type.ime());
            root.setPadding(edges.left,edges.top,edges.right,Math.max(edges.bottom,keyboard.bottom));
            return insets;
        });
        surface.requestApplyInsets();
    }

    private void showTab(int tab,String target) {
        if(video!=null)hideVideo();
        if(active!=tab)pauseWeb(web[active]);
        active=tab;
        boolean newPage=web[tab]==null;
        if(newPage)installWeb(tab);
        for(int i=0;i<panes.length;i++){
            if(panes[i]!=null)panes[i].setVisibility(i==tab?View.VISIBLE:View.GONE);
        }
        title.setText(TITLE[tab]);
        web[tab].onResume();
        if(offlineHome!=null){if(tab==Routes.HOME)offlineHome.onResume();else offlineHome.onPause();}
        if(target!=null&&Routes.classify(target)==tab&&!target.equals(last[tab]))open(tab,target);
        else if(newPage)open(tab,last[tab]==null?Routes.initial(tab):last[tab]);
    }

    private void installWeb(int tab){
        if(panes[tab]!=null)content.removeView(panes[tab]);
        FrameLayout pane=panes[tab]=new FrameLayout(this);
        pane.setBackgroundColor(BASE);content.addView(pane,new FrameLayout.LayoutParams(-1,-1));
        WebView view=web[tab]=new WebView(this); view.setBackgroundColor(BASE);
        pane.addView(view,new FrameLayout.LayoutParams(-1,-1));
        view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings=view.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSafeBrowsingEnabled(true);settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setSupportMultipleWindows(false);settings.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);

        ProgressBar bar=progress[tab]=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);bar.setProgressTintList(ColorStateList.valueOf(ACCENT[tab]));
        pane.addView(bar,new FrameLayout.LayoutParams(-1,dp(3),Gravity.TOP));
        LinearLayout error=column();
        error.setGravity(Gravity.CENTER);error.setPadding(dp(20),dp(16),dp(20),dp(16));
        error.setBackgroundColor(BASE);
        error.addView(label("Страница не загрузилась",20,TEXT));
        Button retry=new Button(this);retry.setText("Повторить");retry.setAllCaps(false);
        retry.setOnClickListener(v->reload());error.addView(retry);
        FrameLayout failurePane=new FrameLayout(this);
        errors[tab]=failurePane;
        if(tab==Routes.HOME){
            offlineHome=createOfflineHome();
            failurePane.addView(offlineHome,new FrameLayout.LayoutParams(-1,-1));
        }else failurePane.addView(error,new FrameLayout.LayoutParams(-1,-1));
        failurePane.setVisibility(View.GONE);pane.addView(failurePane,new FrameLayout.LayoutParams(-1,-1));

        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest request){
                if(!request.isForMainFrame())return false;
                String url=request.getUrl().toString();
                int dest=Routes.classify(url);
                if(Routes.mayStayInTab(tab,url))return false;
                if(active!=tab||!request.hasGesture())return true;
                if(dest>=0)showTab(dest,url);
                else if(dest==Routes.EXTERNAL)external(url);
                return true;
            }
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon){
                if(!Routes.mayStayInTab(tab,url)){w.stopLoading();return;}
                if(!Routes.isGtaTransit(url))last[tab]=url;
                failurePane.setVisibility(View.GONE);bar.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView w,String url){bar.setVisibility(View.GONE);}
            @Override public void onReceivedError(WebView w,WebResourceRequest request,WebResourceError e){
                if(request.isForMainFrame()){bar.setVisibility(View.GONE);failurePane.setVisibility(View.VISIBLE);}
            }
            @Override public void onReceivedHttpError(WebView w,WebResourceRequest request,WebResourceResponse e){
                if(request.isForMainFrame()&&e.getStatusCode()>=500){
                    bar.setVisibility(View.GONE);failurePane.setVisibility(View.VISIBLE);
                }
            }
            @Override public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail detail){
                if(video!=null)hideVideo();
                pane.removeView(w);w.destroy();web[tab]=null;
                bar.setVisibility(View.GONE);failurePane.setVisibility(View.VISIBLE);return true;
            }
        });
        view.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView w,int value){
                bar.setProgress(value);if(value>=100)bar.setVisibility(View.GONE);
            }
            @Override public void onShowCustomView(View view,CustomViewCallback callback){
                if(active!=tab||video!=null){callback.onCustomViewHidden();return;}
                video=view;videoCallback=callback;beforeFullscreen=getWindow().getDecorView().getSystemUiVisibility();
                if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null)
                    getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
                else getWindow().getDecorView().setSystemUiVisibility(5894);
                fullscreen.addView(view,new FrameLayout.LayoutParams(-1,-1));
                fullscreen.setVisibility(View.VISIBLE);root.setVisibility(View.INVISIBLE);
            }
            @Override public void onHideCustomView(){hideVideo();}
        });
    }

    private WebView createOfflineHome(){
        if(offlineHome!=null){
            if(offlineHome.getParent() instanceof FrameLayout)
                ((FrameLayout)offlineHome.getParent()).removeView(offlineHome);
            return offlineHome;
        }
        WebView view=new WebView(this);
        view.setBackgroundColor(BASE);view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings=view.getSettings();
        settings.setJavaScriptEnabled(false);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        view.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest request){
                Uri uri=request.getUrl();
                String file=uri.getEncodedPath();
                String mime=null;
                if("GET".equals(request.getMethod())&&LOCAL_HUB.equals(uri.getScheme()+"://"+uri.getEncodedAuthority())){
                    if("/".equals(file)){file="/index.html";mime="text/html";}
                    else if("/style.css".equals(file)||"/hub-nav-v23.css".equals(file)||"/shared/hub-search-v1.css".equals(file))mime="text/css";
                    else if("/mark.svg".equals(file))mime="image/svg+xml";
                    else if("/youtube-avatar.webp".equals(file)||"/telegram-avatar.webp".equals(file))mime="image/webp";
                }
                if(mime!=null)try{
                    return new WebResourceResponse(mime,mime.equals("image/webp")?null:"UTF-8",getAssets().open("hub"+file));
                }catch(IOException ignored){}
                return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",
                        Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest request){
                if(active!=Routes.HOME||!request.isForMainFrame()||!request.hasGesture())return true;
                String url=request.getUrl().toString();
                int dest=Routes.classify(url);
                if(dest==Routes.HOME)open(Routes.HOME,url);
                else if(dest>=0)showTab(dest,url);
                else if(dest==Routes.EXTERNAL&&!(LOCAL_HUB+"/").equals(url))external(url);
                return true;
            }
        });
        view.loadUrl(LOCAL_HUB+"/");
        return view;
    }

    private void open(int tab,String url){
        if(web[tab]==null||Routes.classify(url)!=tab)return;
        if(!Routes.isGtaTransit(url))last[tab]=url;
        errors[tab].setVisibility(View.GONE);web[tab].loadUrl(url);
    }
    private void pauseWeb(WebView view) {
        if(view!=null){
            view.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){m.pause()})",null);
            view.onPause();
        }
    }
    private void reload(){
        if(web[active]==null){showTab(active,null);return;}
        if(errors[active].getVisibility()==View.VISIBLE)open(active,last[active]==null?Routes.initial(active):last[active]);
        else web[active].reload();
    }
    private void external(String url){
        if(Routes.classify(url)==Routes.INVALID)return;
        try{
            Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));i.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(i);
        }catch(ActivityNotFoundException ignored){
            Toast.makeText(this,"Нет приложения для открытия ссылки",Toast.LENGTH_SHORT).show();
        }
    }
    private void menu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);
        for(int i=0;i<TITLE.length;i++){
            menu.getMenu().add(1,10+i,i,TITLE[i]).setCheckable(true).setChecked(i==active);
        }
        menu.getMenu().setGroupCheckable(1,true,true);
        menu.getMenu().add(2,20,3,"Игровая полка");
        menu.getMenu().add(2,21,4,"Обновления игр");
        menu.getMenu().add(2,22,5,"Журнал проектов");
        menu.getMenu().add(2,23,6,"Аккаунт NTS");
        menu.getMenu().add(2,24,7,"Предложить идею");
        menu.getMenu().add(0,1,10,"Открыть в браузере");
        menu.getMenu().add(0,2,11,"Поделиться страницей");
        menu.getMenu().add(0,4,12,"Проверить обновления");
        menu.setOnMenuItemClickListener(item->{
            String url=last[active]==null?Routes.initial(active):last[active];
            int id=item.getItemId();
            if(id>=10&&id<10+TITLE.length)showTab(id-10,null);
            else if(id>=20&&id<=24){
                String[] sections={"shelf/","updates/","changelog/","account/","ideas/"};
                showTab(Routes.HOME,Routes.initial(Routes.HOME)+sections[id-20]);
            }else if(id==1)external(url);
            else if(item.getItemId()==2){
                Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url);
                startActivity(Intent.createChooser(send,"Поделиться"));
            }else if(id==4)ReleaseUpdates.check(this,true);
            return true;
        });menu.show();
    }
    private void hideVideo(){
        if(video==null)return;
        fullscreen.removeAllViews();fullscreen.setVisibility(View.GONE);root.setVisibility(View.VISIBLE);video=null;
        if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null)
            getWindow().getInsetsController().show(WindowInsets.Type.systemBars());
        else getWindow().getDecorView().setSystemUiVisibility(beforeFullscreen);
        WebChromeClient.CustomViewCallback callback=videoCallback;videoCallback=null;
        if(callback!=null)callback.onCustomViewHidden();
    }
    private void back(){
        if(video!=null){hideVideo();return;}
        WebView w=web[active];
        if(w!=null&&active==Routes.GTA&&Routes.isGtaTransit(w.getUrl())){
            open(Routes.GTA,Routes.initial(Routes.GTA)+"login");return;
        }
        if(w!=null&&w.canGoBack()&&errors[active].getVisibility()!=View.VISIBLE){w.goBack();return;}
        if(active!=Routes.HOME){showTab(Routes.HOME,null);return;}
        finish();
    }
    @Override public void onBackPressed(){back();}
    @Override protected void onPause(){pauseWeb(web[active]);if(offlineHome!=null)offlineHome.onPause();super.onPause();}
    @Override protected void onStop(){super.onStop();new Thread(()->CookieManager.getInstance().flush(),"nts-session-save").start();}
    @Override protected void onResume(){super.onResume();if(web[active]!=null)web[active].onResume();if(active==Routes.HOME&&offlineHome!=null)offlineHome.onResume();}
    @Override protected void onSaveInstanceState(Bundle out){
        out.putInt("tab",active);
        for(int i=0;i<last.length;i++){
            String url=last[i];
            if(url!=null&&!Routes.isGtaTransit(url)&&!url.contains("?")&&!url.contains("#"))out.putString("url"+i,url);
        }
        super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy(){
        hideVideo();
        for(WebView w:web) if(w!=null){
            w.stopLoading();
            if(w.getParent() instanceof FrameLayout)((FrameLayout)w.getParent()).removeView(w);
            w.destroy();
        }
        if(offlineHome!=null){
            if(offlineHome.getParent() instanceof FrameLayout)((FrameLayout)offlineHome.getParent()).removeView(offlineHome);
            offlineHome.destroy();
        }
        super.onDestroy();
    }
}

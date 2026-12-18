package com.yiji.ledger;

import android.os.Bundle;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.Bridge;
import com.getcapacitor.BridgeActivity;

/**
 * 硬件返回键逐层返回。
 *
 * 本工程没有安装 @capacitor/app，BridgeActivity 也不会把返回键派发给 JS，
 * 因此这里在 Activity 的 OnBackPressedDispatcher 上注册一个始终启用的回调，
 * 把返回键交给网页里的 window.YijiBack.handle()：
 *   true  → 网页已消费（关掉一层弹窗 / 回到首页 / 提示再按一次）
 *   false → 已在最上层，由原生 finish() 退出应用
 *
 * JS 未加载、执行出错或 bridge 为空时都按「允许退出」处理，不会卡死应用。
 */
public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                final Bridge b = getBridge();
                if (b == null) {
                    MainActivity.this.finish();
                    return;
                }
                b.eval(
                    "(function(){try{return !!(window.YijiBack && window.YijiBack.handle())}catch(e){return false}})()",
                    value -> {
                        if (!"true".equals(value)) {
                            MainActivity.this.finish();
                        }
                    }
                );
            }
        });
    }
}

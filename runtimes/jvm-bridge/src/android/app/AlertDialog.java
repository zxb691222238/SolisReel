package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.Button;
import android.widget.ListAdapter;
import android.widget.ListView;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public class AlertDialog extends Dialog {
    private CharSequence message = "";
    private View customTitleView;
    private View customView;
    private CharSequence[] items;
    private ListAdapter itemsAdapter;
    private ListView listView;
    private String choiceMode = "none";
    private int checkedItem = -1;
    private boolean[] checkedItems;
    private OnClickListener itemsListener;
    private OnMultiChoiceClickListener multiChoiceListener;
    private CharSequence positiveText = "";
    private CharSequence negativeText = "";
    private CharSequence neutralText = "";
    private OnClickListener positiveListener;
    private OnClickListener negativeListener;
    private OnClickListener neutralListener;
    private Button positiveBtn;
    private Button negativeBtn;
    private Button neutralBtn;

    protected AlertDialog(Context context) {
        super(context);
    }

    protected AlertDialog(Context context, int themeResId) {
        super(context, themeResId);
    }

    public void setMessage(CharSequence message) {
        this.message = message == null ? "" : message;
    }

    public void setCustomTitle(View customTitleView) {
        this.customTitleView = customTitleView;
    }

    public void setView(View view) {
        this.customView = view;
    }

    public void setButton(int whichButton, CharSequence text, OnClickListener listener) {
        if (whichButton == BUTTON_POSITIVE) {
            this.positiveText = text == null ? "" : text;
            this.positiveListener = listener;
        } else if (whichButton == BUTTON_NEGATIVE) {
            this.negativeText = text == null ? "" : text;
            this.negativeListener = listener;
        } else if (whichButton == BUTTON_NEUTRAL) {
            this.neutralText = text == null ? "" : text;
            this.neutralListener = listener;
        }
    }

    public Button getButton(int whichButton) {
        if (whichButton == BUTTON_POSITIVE) {
            if (positiveBtn == null) {
                positiveBtn = new Button(getContext());
                positiveBtn.setText(positiveText);
            }
            return positiveBtn;
        }
        if (whichButton == BUTTON_NEGATIVE) {
            if (negativeBtn == null) {
                negativeBtn = new Button(getContext());
                negativeBtn.setText(negativeText);
            }
            return negativeBtn;
        }
        if (whichButton == BUTTON_NEUTRAL) {
            if (neutralBtn == null) {
                neutralBtn = new Button(getContext());
                neutralBtn.setText(neutralText);
            }
            return neutralBtn;
        }
        return new Button(getContext());
    }

    public ListView getListView() {
        if (listView == null) {
            listView = new ListView(getContext());
        }
        return listView;
    }

    @Override
    protected View getCustomViewRoot() {
        return customView != null ? customView : super.getCustomViewRoot();
    }

    private String resolveTitle() {
        String direct = getTitle() == null ? "" : getTitle().toString().trim();
        if (!direct.isEmpty()) return direct;
        return extractTextFromView(customTitleView);
    }

    @Override
    public JsonObject toJsonObject() {
        JsonObject obj = new JsonObject();
        obj.addProperty("dialog_id", getDialogId());
        obj.addProperty("title", resolveTitle());
        obj.addProperty("message", message == null ? "" : message.toString());
        obj.addProperty("choice_mode", choiceMode);
        obj.addProperty("checked_item", checkedItem);
        obj.addProperty("cancelable", isCancelable());

        JsonArray itemsArr = new JsonArray();
        if (items != null) {
            for (int i = 0; i < items.length; i++) {
                JsonObject it = new JsonObject();
                it.addProperty("index", i);
                it.addProperty("label", items[i] == null ? "" : items[i].toString());
                boolean isChecked = ("single".equals(choiceMode) && i == checkedItem)
                        || ("multi".equals(choiceMode) && checkedItems != null && i < checkedItems.length && checkedItems[i]);
                it.addProperty("checked", isChecked);
                itemsArr.add(it);
            }
        } else if (itemsAdapter != null) {
            for (int i = 0; i < itemsAdapter.getCount(); i++) {
                Object row = itemsAdapter.getItem(i);
                JsonObject it = new JsonObject();
                it.addProperty("index", i);
                it.addProperty("label", row == null ? "" : String.valueOf(row));
                it.addProperty("checked", "single".equals(choiceMode) && i == checkedItem);
                itemsArr.add(it);
            }
        }
        obj.add("items", itemsArr);

        JsonArray inputs = new JsonArray();
        JsonArray blocks = new JsonArray();
        serializeViewTree(getCustomViewRoot(), inputs, blocks);
        obj.add("inputs", inputs);
        obj.add("blocks", blocks);

        JsonObject btns = new JsonObject();
        String pos = positiveBtn != null && !String.valueOf(positiveBtn.getText()).isEmpty()
                ? String.valueOf(positiveBtn.getText())
                : (positiveText == null ? "" : positiveText.toString());
        String neg = negativeBtn != null && !String.valueOf(negativeBtn.getText()).isEmpty()
                ? String.valueOf(negativeBtn.getText())
                : (negativeText == null ? "" : negativeText.toString());
        String neu = neutralBtn != null && !String.valueOf(neutralBtn.getText()).isEmpty()
                ? String.valueOf(neutralBtn.getText())
                : (neutralText == null ? "" : neutralText.toString());
        if (!pos.isEmpty()) btns.addProperty("positive", pos);
        if (!neg.isEmpty()) btns.addProperty("negative", neg);
        if (!neu.isEmpty()) btns.addProperty("neutral", neu);
        obj.add("buttons", btns);
        return obj;
    }

    @Override
    public void handleReply(String eventType, int which, Boolean checked, String viewId) {
        if ("cancel".equals(eventType)) {
            cancel();
            return;
        }
        if ("view_click".equals(eventType)) {
            clickViewById(viewId);
            return;
        }
        if ("item".equals(eventType) || "choice".equals(eventType)) {
            if ("single".equals(choiceMode)) {
                this.checkedItem = which;
                getListView().setItemChecked(which, true);
                if (itemsListener != null) {
                    itemsListener.onClick(this, which);
                }
            } else if ("multi".equals(choiceMode)) {
                boolean nextChecked = checked != null ? checked : true;
                if (checkedItems != null && which >= 0 && which < checkedItems.length) {
                    checkedItems[which] = nextChecked;
                }
                if (multiChoiceListener != null) {
                    multiChoiceListener.onClick(this, which, nextChecked);
                }
            } else {
                if (itemsListener != null) {
                    itemsListener.onClick(this, which);
                }
                dismiss();
            }
            return;
        }
        if ("button".equals(eventType)) {
            Button customBtn = which == BUTTON_POSITIVE ? positiveBtn
                    : (which == BUTTON_NEGATIVE ? negativeBtn
                    : (which == BUTTON_NEUTRAL ? neutralBtn : null));
            if (customBtn != null && customBtn.getOnClickListener() != null) {
                customBtn.performClick();
                return;
            }
            OnClickListener l = which == BUTTON_POSITIVE ? positiveListener
                    : (which == BUTTON_NEGATIVE ? negativeListener
                    : (which == BUTTON_NEUTRAL ? neutralListener : null));
            if (l != null) {
                l.onClick(this, which);
            }
            dismiss();
        }
    }

    public static class Builder {
        private final Context context;
        private CharSequence title = "";
        private CharSequence message = "";
        private View customTitleView;
        private View customView;
        private boolean cancelable = true;
        private CharSequence[] items;
        private ListAdapter itemsAdapter;
        private String choiceMode = "none";
        private int checkedItem = -1;
        private boolean[] checkedItems;
        private OnClickListener itemsListener;
        private OnMultiChoiceClickListener multiChoiceListener;
        private CharSequence positiveText = "";
        private CharSequence negativeText = "";
        private CharSequence neutralText = "";
        private OnClickListener positiveListener;
        private OnClickListener negativeListener;
        private OnClickListener neutralListener;
        private OnCancelListener onCancelListener;
        private OnDismissListener onDismissListener;
        private OnKeyListener onKeyListener;

        public Builder(Context context) {
            this.context = context;
        }

        public Builder(Context context, int themeResId) {
            this.context = context;
        }

        public Context getContext() { return context; }
        public Builder setTitle(CharSequence title) { this.title = title == null ? "" : title; return this; }
        public Builder setTitle(int titleId) { this.title = String.valueOf(titleId); return this; }
        public Builder setCustomTitle(View customTitleView) { this.customTitleView = customTitleView; return this; }
        public Builder setMessage(CharSequence message) { this.message = message == null ? "" : message; return this; }
        public Builder setMessage(int messageId) { this.message = String.valueOf(messageId); return this; }
        public Builder setView(View view) { this.customView = view; return this; }
        public Builder setCancelable(boolean cancelable) { this.cancelable = cancelable; return this; }

        public Builder setItems(CharSequence[] items, OnClickListener listener) {
            this.items = items;
            this.choiceMode = "items";
            this.itemsListener = listener;
            return this;
        }

        public Builder setSingleChoiceItems(CharSequence[] items, int checkedItem, OnClickListener listener) {
            this.items = items;
            this.choiceMode = "single";
            this.checkedItem = checkedItem;
            this.itemsListener = listener;
            return this;
        }

        public Builder setSingleChoiceItems(ListAdapter adapter, int checkedItem, OnClickListener listener) {
            this.itemsAdapter = adapter;
            this.choiceMode = "single";
            this.checkedItem = checkedItem;
            this.itemsListener = listener;
            return this;
        }

        public Builder setMultiChoiceItems(CharSequence[] items, boolean[] checkedItems, OnMultiChoiceClickListener listener) {
            this.items = items;
            this.choiceMode = "multi";
            this.checkedItems = checkedItems;
            this.multiChoiceListener = listener;
            return this;
        }

        public Builder setPositiveButton(CharSequence text, OnClickListener listener) {
            this.positiveText = text == null ? "" : text;
            this.positiveListener = listener;
            return this;
        }

        public Builder setPositiveButton(int textId, OnClickListener listener) {
            return setPositiveButton("确定", listener);
        }

        public Builder setNegativeButton(CharSequence text, OnClickListener listener) {
            this.negativeText = text == null ? "" : text;
            this.negativeListener = listener;
            return this;
        }

        public Builder setNegativeButton(int textId, OnClickListener listener) {
            return setNegativeButton("取消", listener);
        }

        public Builder setNeutralButton(CharSequence text, OnClickListener listener) {
            this.neutralText = text == null ? "" : text;
            this.neutralListener = listener;
            return this;
        }

        public Builder setNeutralButton(int textId, OnClickListener listener) {
            return setNeutralButton("其他", listener);
        }

        public Builder setOnCancelListener(OnCancelListener listener) { this.onCancelListener = listener; return this; }
        public Builder setOnDismissListener(OnDismissListener listener) { this.onDismissListener = listener; return this; }
        public Builder setOnKeyListener(OnKeyListener listener) { this.onKeyListener = listener; return this; }

        public AlertDialog create() {
            AlertDialog d = new AlertDialog(context);
            d.setTitle(title);
            d.setMessage(message);
            d.setCustomTitle(customTitleView);
            d.setView(customView);
            d.setCancelable(cancelable);
            d.items = items;
            d.itemsAdapter = itemsAdapter;
            d.choiceMode = choiceMode;
            d.checkedItem = checkedItem;
            if (checkedItem >= 0) {
                d.getListView().setItemChecked(checkedItem, true);
            }
            d.checkedItems = checkedItems;
            d.itemsListener = itemsListener;
            d.multiChoiceListener = multiChoiceListener;
            d.positiveText = positiveText;
            d.negativeText = negativeText;
            d.neutralText = neutralText;
            d.positiveListener = positiveListener;
            d.negativeListener = negativeListener;
            d.neutralListener = neutralListener;
            d.setOnCancelListener(onCancelListener);
            d.setOnDismissListener(onDismissListener);
            d.setOnKeyListener(onKeyListener);
            return d;
        }

        public AlertDialog show() {
            AlertDialog d = create();
            d.show();
            return d;
        }
    }
}

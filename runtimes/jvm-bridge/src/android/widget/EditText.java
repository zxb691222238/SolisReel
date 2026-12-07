package android.widget;

import android.content.Context;
import android.text.Editable;

public class EditText extends TextView {
    private int inputType = 1;
    private Editable editable = new Editable.SimpleEditable("");

    public EditText(Context context) {
        super(context);
    }

    @Override
    public void setText(CharSequence text) {
        String s = text == null ? "" : text.toString();
        super.setText(s);
        this.editable = new Editable.SimpleEditable(s);
    }

    @Override
    public Editable getText() {
        return editable;
    }

    @Override
    public void setHint(CharSequence hint) {
        super.setHint(hint);
    }

    public void setInputType(int type) { this.inputType = type; }
    public int getInputType() { return inputType; }
    public void setSelection(int index) {}
}

package app.mero.explorer;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

/** What he deleted, kept until he says otherwise. */
public class RecycleBinActivity extends AppCompatActivity {

    private final List<Trash.Entry> entries = new ArrayList<>();
    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private TextView count;
    private TextView empty;
    private Button emptyButton;
    private BinAdapter adapter;

    private boolean entered;
    /** Everything in the bin; what is shown is this, narrowed by the search bar. */
    private final List<Trash.Entry> allEntries = new ArrayList<>();
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bin);
        Ui.systemBars(this);

        root = findViewById(R.id.binRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        count = findViewById(R.id.binCount);
        empty = findViewById(R.id.binEmpty);
        emptyButton = findViewById(R.id.binEmptyButton);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.bin_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        applyColours();

        adapter = new BinAdapter();
        ListView list = findViewById(R.id.binList);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < entries.size()) {
                    showEntry(entries.get(position));
                }
            }
        });

        emptyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(RecycleBinActivity.this)
                        .setTitle(R.string.bin_empty_action)
                        .setMessage(getString(R.string.confirm_delete_body, entries.size()))
                        .setNegativeButton(R.string.btn_cancel, null)
                        .setPositiveButton(R.string.btn_delete, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Trash.clear(RecycleBinActivity.this);
                                refresh();
                            }
                        })
                        .show();
            }
        });

        refresh();
    }

    private void applyColours() {
        int text = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        count.setTextColor(Palette.textDim(this));
        SearchBar.wire(findViewById(R.id.searchBar), new SearchBar.OnQuery() {
            @Override
            public void onQuery(String text) {
                String next = text == null ? "" : text;
                if (next.equals(query)) {
                    return;
                }
                query = next;
                applyQuery();
            }
        });
        empty.setTextColor(Palette.textDim(this));
        findViewById(R.id.binList).setBackgroundColor(Palette.background(this));
        emptyButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Palette.accent(this)));
        emptyButton.setTextColor(Palette.onAccent(this));
    }

    private void refresh() {
        allEntries.clear();
        allEntries.addAll(Trash.list(this));
        applyQuery();
        if (!entered && !entries.isEmpty()) {
            entered = true;
            Motion.cascadeWhenReady((ListView) findViewById(R.id.binList), true);
        }
    }

    /** Typing narrows what is in the bin; nothing leaves this screen. */
    private void applyQuery() {
        if (adapter == null) {
            return;
        }
        String needle = SearchBar.needle(query);
        entries.clear();
        for (Trash.Entry entry : allEntries) {
            if (SearchBar.matches(entry.name, needle)) {
                entries.add(entry);
            }
        }
        adapter.notifyDataSetChanged();
        if (!needle.isEmpty()) {
            count.setText(getString(R.string.search_count_inline, entries.size()));
            empty.setVisibility(View.GONE);
            emptyButton.setVisibility(View.GONE);
            return;
        }
        count.setText(getString(R.string.items_count, entries.size()));
        empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        emptyButton.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showEntry(final Trash.Entry entry) {
        new AlertDialog.Builder(this)
                .setTitle(entry.name)
                .setMessage(entry.original)
                .setNegativeButton(R.string.bin_delete_forever, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Trash.deleteForGood(entry);
                        refresh();
                    }
                })
                .setPositiveButton(R.string.bin_restore, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (Trash.restore(entry)) {
                            Ui.toast(RecycleBinActivity.this, getString(R.string.bin_restored));
                        } else {
                            Ui.toast(RecycleBinActivity.this, getString(R.string.failed));
                        }
                        refresh();
                    }
                })
                .show();
    }

    private final class BinAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Object getItem(int position) {
            return entries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(RecycleBinActivity.this)
                        .inflate(R.layout.row_file, parent, false);
            }
            Trash.Entry entry = entries.get(position);
            ImageView icon = view.findViewById(R.id.rowIcon);
            TextView name = view.findViewById(R.id.rowName);
            TextView detail = view.findViewById(R.id.rowDetail);
            view.findViewById(R.id.rowCheck).setVisibility(View.GONE);
            view.findViewById(R.id.rowMenu).setVisibility(View.GONE);

            icon.setImageResource(R.drawable.ic_bin);
            icon.setColorFilter(Palette.accent(RecycleBinActivity.this));
            name.setText(entry.name);
            name.setTextColor(Palette.text(RecycleBinActivity.this));
            detail.setText(entry.original);
            detail.setTextColor(Palette.textDim(RecycleBinActivity.this));
            return view;
        }
    }
}

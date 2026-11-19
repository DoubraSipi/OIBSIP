package com.oibsip.unitconverter;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;

import java.util.List;

/** QuickSpace: saved conversion workspaces with recents, favourites and recovery. */
public class QuickSpaceActivity extends BaseActivity {

    private WorkspaceRepository repository;
    private SettingsManager settingsManager;

    private LinearLayout recoveryBanner;
    private LinearLayout favouritesContainer;
    private LinearLayout recentsContainer;
    private TextView emptyFavouritesText;
    private TextView emptyWorkspacesText;

    private interface NameCallback {
        void onName(String name);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quick_space);

        repository = new JsonWorkspaceRepository(this);
        settingsManager = new SettingsManager(this);

        recoveryBanner = findViewById(R.id.recoveryBanner);
        favouritesContainer = findViewById(R.id.favouritesContainer);
        recentsContainer = findViewById(R.id.recentsContainer);
        emptyFavouritesText = findViewById(R.id.emptyFavouritesText);
        emptyWorkspacesText = findViewById(R.id.emptyWorkspacesText);

        findViewById(R.id.newWorkspaceButton).setOnClickListener(v ->
                showNameDialog(getString(R.string.workspace_new), null, this::createWorkspace));
        findViewById(R.id.dismissRecoveryButton).setOnClickListener(v ->
                recoveryBanner.setVisibility(View.GONE));

        if (repository.consumeRecoveryNotice()) {
            recoveryBanner.setVisibility(View.VISIBLE);
        }
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        List<Workspace> favourites = repository.getFavourites();
        favouritesContainer.removeAllViews();
        for (Workspace workspace : favourites) {
            favouritesContainer.addView(createRow(workspace));
        }
        emptyFavouritesText.setVisibility(favourites.isEmpty() ? View.VISIBLE : View.GONE);

        List<Workspace> recents = repository.getRecents(WorkspaceJson.MAX_RECENTS);
        recentsContainer.removeAllViews();
        for (Workspace workspace : recents) {
            recentsContainer.addView(createRow(workspace));
        }
        emptyWorkspacesText.setVisibility(recents.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private View createRow(final Workspace workspace) {
        View row = getLayoutInflater().inflate(R.layout.item_workspace, recentsContainer, false);
        TextView name = row.findViewById(R.id.workspaceNameText);
        TextView summary = row.findViewById(R.id.workspaceSummaryText);
        ImageButton star = row.findViewById(R.id.favouriteButton);
        MaterialButton open = row.findViewById(R.id.openWorkspaceButton);
        MaterialButton rename = row.findViewById(R.id.renameWorkspaceButton);
        MaterialButton delete = row.findViewById(R.id.deleteWorkspaceButton);

        name.setText(workspace.name);
        summary.setText(workspace.describe());
        star.setImageResource(workspace.favourite
                ? R.drawable.ic_star : R.drawable.ic_star_border);
        star.setContentDescription(getString(R.string.workspace_add_favourite));
        star.setOnClickListener(v -> {
            if (!repository.setFavourite(workspace.id, !workspace.favourite)) {
                showError();
            }
            render();
        });
        open.setOnClickListener(v -> openWorkspace(workspace));
        rename.setOnClickListener(v -> showNameDialog(getString(R.string.rename),
                workspace.name, value -> {
                    if (!repository.rename(workspace.id, value)) showError();
                    render();
                }));
        delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.delete_workspace)
                .setMessage(getString(R.string.workspace_delete_confirm, workspace.name))
                .setPositiveButton(R.string.confirm, (dialog, which) -> {
                    if (!repository.delete(workspace.id)) showError();
                    render();
                })
                .setNegativeButton(R.string.cancel, null)
                .show());
        return row;
    }

    private void createWorkspace(String name) {
        String category = settingsManager.getDefaultCategory();
        if (!Converter.getCategories().contains(category)) category = Converter.LENGTH;
        List<String> units = Converter.getUnits(category);
        String source = units.get(0);
        String target = units.size() > 1 ? units.get(1) : source;

        ConversionConfig config;
        try {
            config = ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                    .value("1")
                    .source(source)
                    .addTarget(target)
                    .precision(settingsManager.getDecimalPrecision())
                    .numberFormat(settingsManager.getNumberFormat())
                    .note(category)
                    .build();
        } catch (ConversionConfig.ValidationException e) {
            showError();
            return;
        }
        if (repository.create(name, config.toJson()) == null) showError();
        render();
    }

    private void openWorkspace(Workspace workspace) {
        ConversionConfig config = workspace.config();
        if (config == null) {
            Toast.makeText(this, R.string.workspace_invalid_config, Toast.LENGTH_LONG).show();
            return;
        }
        if (repository.touch(workspace.id) == null) showError();

        Class<?> target;
        if (ConversionConfig.TYPE_UNIT.equals(config.getType())
                || ConversionConfig.TYPE_CURRENCY.equals(config.getType())) {
            target = MultiConvertActivity.class;
        } else {
            target = TimeActivity.class;
        }
        NavigationHelper.startWithConfig(this, target, config);
    }

    private void showNameDialog(String title, String initial, final NameCallback callback) {
        View view = getLayoutInflater().inflate(R.layout.dialog_workspace_name, null);
        EditText input = view.findViewById(R.id.workspaceNameInput);
        if (initial != null) {
            input.setText(initial);
            input.setSelection(input.getText().length());
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(R.string.save, (d, which) -> {
                    String name = input.getText() != null ? input.getText().toString().trim() : "";
                    if (name.isEmpty()) {
                        Toast.makeText(this, R.string.workspace_error, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    callback.onName(name);
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
    }

    private void showError() {
        Toast.makeText(this, R.string.workspace_error, Toast.LENGTH_SHORT).show();
    }
}

package com.itismob.s02.group5.animomap.ui.auth;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.itismob.s02.group5.animomap.MainActivity;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.data.UserAccount;
import com.itismob.s02.group5.animomap.data.UserRepository;
import com.itismob.s02.group5.animomap.ui.groups.GroupsDataSource;
import com.itismob.s02.group5.animomap.ui.profile.ProfileRepository;
import com.itismob.s02.group5.animomap.ui.profile.UserProfile;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    // Key for passing the new account's email from RegisterActivity back to this screen
    public static final String EXTRA_EMAIL = "EXTRA_EMAIL";

    // Only DLSU student emails can log in, e.g. juan_delacruz@dlsu.edu.ph
    private static final String DLSU_DOMAIN = "@dlsu.edu.ph";

    // Views
    private EditText etEmail, etPassword;
    private Button btnLogin;
    private TextView tvGoToRegister;

    // Opens the Register screen; when an account is created, its email comes back here
    private final ActivityResultLauncher<Intent> registerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                    return; // user went back without creating an account
                }
                String newEmail = result.getData().getStringExtra(EXTRA_EMAIL);
                etEmail.setText(newEmail);
                etPassword.setText("");
                etPassword.requestFocus();
                Toast.makeText(this, "Account created. Log in to continue.", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Already logged in (and never logged out): skip straight to the app
        if (Session.isLoggedIn(this)) {
            openMainApp();
            return;
        }

        // Light status bar icons, since Animo Map always uses a dark background
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_login);

        // Keep the screen clear of the status bar, navigation bar and keyboard
        View root = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        final int padLeft = root.getPaddingLeft();
        final int padTop = root.getPaddingTop();
        final int padRight = root.getPaddingRight();
        final int padBottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(padLeft + bars.left, padTop + bars.top, padRight + bars.right, padBottom + bars.bottom);
            return insets;
        });

        // Instantiate views
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvGoToRegister = findViewById(R.id.tvGoToRegister);

        // Buttons
        btnLogin.setOnClickListener(v -> logIn());
        tvGoToRegister.setOnClickListener(v ->
                registerLauncher.launch(new Intent(this, RegisterActivity.class)));

        // Pressing "Done" on the keyboard also logs in
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                logIn();
                return true;
            }
            return false;
        });
    }

    /*
     * LOG IN: checks the email and password against the saved accounts, then opens the main app (Map tab).
     */
    private void logIn() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email)) {
            showError(etEmail, "Enter your DLSU email");
            return;
        }
        if (!isDlsuEmail(email)) {
            showError(etEmail, "Use your @dlsu.edu.ph email");
            return;
        }
        if (TextUtils.isEmpty(password)) {
            showError(etPassword, "Enter your password");
            return;
        }

        // Check the account in the background, so the screen doesn't freeze
        btnLogin.setEnabled(false);
        UserRepository users = new UserRepository(this);
        ProfileRepository profiles = new ProfileRepository(this);
        AnimoMapDatabase.runInBackground(() -> {
            UserAccount account = users.checkLogin(email, password);
            // Their profile too, so their photo shows right away in comments and groups
            UserProfile profile = account == null ? null : profiles.loadProfile(account.getId());

            runOnUiThread(() -> {
                btnLogin.setEnabled(true);
                if (account == null) {
                    // Same message for a wrong email or a wrong password, so nobody can guess who has an account
                    showError(etPassword, "Email or password is incorrect");
                    return;
                }
                // Remember who logged in (including their role and photo), then open the app
                Session.logIn(this, account);
                if (profile != null) {
                    Session.updateProfile(this, profile.getFullName(), profile.getUsername(), profile.getPhotoUri());
                }
                // Location sharing starts off for every new login
                GroupsDataSource.setMySharing(GroupsDataSource.AUDIENCE_OFF, "");
                openMainApp();
            });
        });
    }

    // ---------- Helpers ----------

    /*
     * Opens the main app. Removes Login from the back stack, so pressing Back in the app won't return here.
     */
    private void openMainApp() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /*
     * Shows a red error on the field and moves the cursor there.
     */
    private void showError(EditText field, String message) {
        field.setError(message);
        field.requestFocus();
    }

    /*
     * True if the email is a valid address ending in @dlsu.edu.ph.
     * RegisterActivity uses this too, so both screens follow the same rule.
     */
    static boolean isDlsuEmail(String email) {
        String lower = email.trim().toLowerCase(Locale.ROOT);
        return lower.endsWith(DLSU_DOMAIN)
                && lower.length() > DLSU_DOMAIN.length()
                && Patterns.EMAIL_ADDRESS.matcher(lower).matches();
    }
}
package org.fedorahosted.freeotp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatEditText;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import org.fedorahosted.freeotp.main.Activity;

import java.util.Locale;

import me.gosimple.nbvcxz.Nbvcxz;
import me.gosimple.nbvcxz.resources.Configuration;
import me.gosimple.nbvcxz.resources.ConfigurationBuilder;
import me.gosimple.nbvcxz.scoring.Result;

public class ChangePasswordActivity extends AppCompatActivity {
    private static class Evaluator extends AsyncTask<String, Void, Result> {
        interface OnResultListener {
            void onResult(Result result);
        }

        private OnResultListener mOnResultListener;
        private Locale mLocale;

        Evaluator(Locale locale, OnResultListener listener) {
            mOnResultListener = listener;
            mLocale = locale;
        }

        @Override
        protected Result doInBackground(String... strings) {
            Configuration cfg = new ConfigurationBuilder().setLocale(mLocale).createConfiguration();
            return new Nbvcxz(cfg).estimate(strings[0]);
        }

        @Override
        protected void onPostExecute(Result result) {
            mOnResultListener.onResult(result);
        }
    }

    private static final String LOGTAG = "ChangePasswordActivity";

    private AppCompatEditText mOldPassword;
    private AppCompatEditText mNewPassword;
    private AppCompatEditText mConfirmNew;
    private MaterialButton mDone;
    private Evaluator mEvaluator;
    private ProgressBar mProgress;
    private TextInputLayout mNewPasswordLayout;
    private TextInputLayout mConfirmNewPasswordLayout;
    private TokenPersistence mTokenBackup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            mTokenBackup = new TokenPersistence(getApplicationContext());
            // It is assumed that User reaches this screen only after TokenBackup Password setup is Provisioned
            /*
            if (!mTokenBackup.isProvisioned()) {
                Intent myIntent = new Intent(this, Activity.class);
                startActivity(myIntent);
                finish();
            }
            */
        } catch (Exception e) {
            Log.e(LOGTAG, "Exception", e);
        }
        // It is assumed that User reaches this screen only after TokenBackup Password setup is Provisioned
        /*
        // Check if we need to display OnBoarding
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        if (!sharedPreferences.getBoolean(OnBoardingActivity.COMPLETED_ONBOARDING, false)) {
            startActivity(new Intent(this, OnBoardingActivity.class));
        }
        */
        setContentView(R.layout.activity_change_password);

        mOldPassword = findViewById(R.id.old_password);
        mNewPassword = findViewById(R.id.new_password);
        mConfirmNew = findViewById(R.id.new_password_confirm);
        mDone = findViewById(R.id.done);
        mProgress = findViewById(R.id.progress);
        mNewPasswordLayout = findViewById(R.id.new_password_layout);
        mConfirmNewPasswordLayout = findViewById(R.id.new_password_confirm_layout);

        mDone.setEnabled(false);
        mDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String oldPassword = mOldPassword.getText().toString();
                String newPassword = mNewPassword.getText().toString();

                try {
                    // Verify if the old password matches the masterkey in local database
                    // Then Use new password to generate the masterkey and store in local database
                    if(mTokenBackup.changeBackupPassword(oldPassword, newPassword)){
                        // toast message that password successfully changed
                        Log.i(LOGTAG, "Backup password changed!");
                    } else {
                        // toast message that password change failed
                        Log.i(LOGTAG, "Backup password change Failed!");
                    }
                } catch (Exception e){
                    Log.e(LOGTAG, "Exception", e);
                }

                Intent myIntent = new Intent(ChangePasswordActivity.this, Activity.class);
                startActivity(myIntent);
                finish();
            }
        });

        mNewPassword.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {

            }

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {

            }

            @Override
            public void afterTextChanged(Editable editable) {
                mConfirmNewPasswordLayout.setVisibility(View.INVISIBLE);
                mConfirmNewPasswordLayout.setError(null);
                mNewPasswordLayout.setError(null);
                mDone.setEnabled(false);
                mConfirmNew.setText("");

                if (mEvaluator != null)
                    mEvaluator.cancel(true);

                if (editable.toString().length() == 0) {
                    mProgress.setVisibility(View.INVISIBLE);
                    return;
                }

                mEvaluator = new Evaluator(getResources().getConfiguration().locale, new Evaluator.OnResultListener() {
                    @Override
                    public void onResult(Result result) {
                        mProgress.setVisibility(View.INVISIBLE);

                        boolean safe = result.isMinimumEntropyMet();
                        String error = result.getFeedback().getWarning();

                        mConfirmNewPasswordLayout.setVisibility(View.VISIBLE);
                        mNewPasswordLayout.setError(safe ? null : error);
                    }
                });

                mProgress.setVisibility(View.VISIBLE);

                mEvaluator.execute(editable.toString());
            }
        });

        mConfirmNew.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {

            }

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {

            }

            @Override
            public void afterTextChanged(Editable editable) {
                String error = getResources().getString(R.string.password_match);
                String password = mNewPassword.getText().toString();
                String confirm = editable.toString();
                boolean match = confirm.equals(password);
                boolean zero = confirm.length() == 0;

                mConfirmNewPasswordLayout.setError(zero || match ? null : error);
                mDone.setEnabled(!zero && match);
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (mEvaluator != null)
            mEvaluator.cancel(true);
    }
}

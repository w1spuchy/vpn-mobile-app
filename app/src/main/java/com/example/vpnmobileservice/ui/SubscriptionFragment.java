package com.example.vpnmobileservice.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.vpnmobileservice.R;
import com.google.android.material.card.MaterialCardView;

/**
 * Экран выбора тарифа подписки.
 * Открывает нижнюю шторку оплаты, а после подтверждения в ней обрабатывает результат попытки покупки.
 */
public class SubscriptionFragment extends Fragment {

    private MaterialCardView cardPlanYearly;
    private MaterialCardView cardPlanMonthly;
    private MaterialCardView cardSubError;
    private TextView tvSubError;

    private boolean yearlySelected = true;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_subscription, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        cardPlanYearly = view.findViewById(R.id.cardPlanYearly);
        cardPlanMonthly = view.findViewById(R.id.cardPlanMonthly);
        cardSubError = view.findViewById(R.id.cardSubError);
        tvSubError = view.findViewById(R.id.tvSubError);

        cardPlanYearly.setOnClickListener(v -> {
            yearlySelected = true;
            cardSubError.setVisibility(View.GONE);
            updatePlanSelection();
        });
        cardPlanMonthly.setOnClickListener(v -> {
            yearlySelected = false;
            cardSubError.setVisibility(View.GONE);
            updatePlanSelection();
        });

        view.findViewById(R.id.btnSubscribe).setOnClickListener(v -> openPaymentSheet());

        getParentFragmentManager().setFragmentResultListener(
                PaymentBottomSheetDialog.REQUEST_KEY,
                getViewLifecycleOwner(),
                (key, result) -> {
                    boolean success = result.getBoolean(PaymentBottomSheetDialog.RESULT_SUCCESS, false);
                    String planName = result.getString(PaymentBottomSheetDialog.RESULT_PLAN_NAME, "");
                    if (!success) {
                        showPurchaseError(planName);
                    }
                }
        );

        updatePlanSelection();
    }

    private void updatePlanSelection() {
        int accent = ContextCompat.getColor(requireContext(), R.color.vpn_accent);
        int stroke = ContextCompat.getColor(requireContext(), R.color.vpn_stroke);

        cardPlanYearly.setStrokeColor(yearlySelected ? accent : stroke);
        cardPlanYearly.setStrokeWidth(yearlySelected ? 4 : 2);

        cardPlanMonthly.setStrokeColor(yearlySelected ? stroke : accent);
        cardPlanMonthly.setStrokeWidth(yearlySelected ? 2 : 4);
    }

    private void openPaymentSheet() {
        cardSubError.setVisibility(View.GONE);
        String planName = getString(yearlySelected ? R.string.plan_yearly_title : R.string.plan_monthly_title);
        String planPrice = getString(yearlySelected ? R.string.plan_yearly_price : R.string.plan_monthly_price);
        PaymentBottomSheetDialog.newInstance(planName, planPrice)
                .show(getParentFragmentManager(), "payment_sheet");
    }

    private void showPurchaseError(String planName) {
        String errorText = getString(R.string.sub_error_msg, planName);
        tvSubError.setText(errorText);
        cardSubError.setVisibility(View.VISIBLE);

        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.sub_error_title)
                .setMessage(errorText)
                .setPositiveButton(R.string.ok, null)
                .show();
    }
}

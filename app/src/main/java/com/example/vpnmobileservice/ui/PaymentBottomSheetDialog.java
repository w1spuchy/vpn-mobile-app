package com.example.vpnmobileservice.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.billing.DemoSubscriptionManager;
import com.example.vpnmobileservice.billing.SubscriptionManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Нижняя шторка оформления подписки.
 * При нажатии на кнопку подтверждения запускает попытку оплаты и возвращает результат родительскому экрану.
 */
public class PaymentBottomSheetDialog extends BottomSheetDialogFragment {

    public static final String REQUEST_KEY = "payment_sheet_result";
    public static final String RESULT_SUCCESS = "payment_success";
    public static final String RESULT_PLAN_NAME = "payment_plan_name";

    private static final String ARG_PLAN_NAME = "plan_name";
    private static final String ARG_PLAN_PRICE = "plan_price";

    public static PaymentBottomSheetDialog newInstance(String planName, String planPrice) {
        PaymentBottomSheetDialog dialog = new PaymentBottomSheetDialog();
        Bundle args = new Bundle();
        args.putString(ARG_PLAN_NAME, planName);
        args.putString(ARG_PLAN_PRICE, planPrice);
        dialog.setArguments(args);
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.bottom_sheet_payment, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        String planName = args != null ? args.getString(ARG_PLAN_NAME, "") : "";
        String planPrice = args != null ? args.getString(ARG_PLAN_PRICE, "") : "";

        ((TextView) view.findViewById(R.id.tvPaySheetPlan)).setText(planName);
        ((TextView) view.findViewById(R.id.tvPaySheetPrice)).setText(planPrice);

        view.findViewById(R.id.btnConfirmPayment).setOnClickListener(v -> {
            SubscriptionManager manager = new DemoSubscriptionManager();
            boolean success = manager.attemptPurchase(planName);

            Bundle result = new Bundle();
            result.putBoolean(RESULT_SUCCESS, success);
            result.putString(RESULT_PLAN_NAME, planName);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
            dismiss();
        });

        view.findViewById(R.id.btnCancelPayment).setOnClickListener(v -> dismiss());
    }
}

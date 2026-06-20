package com.example.shoppinglistapp;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Map;

public class ReceiptScannerActivity extends AppCompatActivity {

    public static final String EXTRA_PRODUCTS = "RECEIPT_PRODUCTS";
    public static final String EXTRA_PRICES = "RECEIPT_PRICES";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_receipt_scanner);

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startBarcodeScanner();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, 102);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 102) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startBarcodeScanner();
            } else {
                finish();
            }
        }
    }

    private void startBarcodeScanner() {
        Intent intent = new Intent(this, ScannerActivity.class);
        startActivityForResult(intent, 200);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 200) {
            if (resultCode == RESULT_OK && data != null) {
                String qrCode = data.getStringExtra(ScannerActivity.EXTRA_BARCODE);
                if (qrCode != null) {
                    processReceiptQR(qrCode);
                }
            } else {
                finish();
            }
        }
    }

    private void processReceiptQR(String qrCode) {
        // Просто парсим QR-код и показываем что получилось
        Map<String, String> params = ReceiptParser.parseQRCode(qrCode);

        String sum = params.get("s");
        String date = params.get("t");

        // Создаем одну запись с суммой чека
        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> prices = new ArrayList<>();

        names.add("Чек от " + (date != null ? date.replace("T", " ") : "неизвестно"));
        prices.add("Сумма: " + (sum != null ? sum : "0") + " руб.");

        Intent resultIntent = new Intent();
        resultIntent.putStringArrayListExtra(EXTRA_PRODUCTS, names);
        resultIntent.putStringArrayListExtra(EXTRA_PRICES, prices);
        setResult(RESULT_OK, resultIntent);

        Toast.makeText(this, "Чек отсканирован!", Toast.LENGTH_SHORT).show();
        finish();
    }
}
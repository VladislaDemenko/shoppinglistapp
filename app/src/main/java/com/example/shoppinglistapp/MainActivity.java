package com.example.shoppinglistapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity implements ProductAdapter.OnItemClickListener {

    private RecyclerView recyclerView;
    private ProductAdapter adapter;
    private List<Product> productList;
    private TextView tvEmpty;
    private Gson gson;
    private String currentScannedBarcode = "";

    // Лаунчер для сканирования обычного штрихкода товара
    private final ActivityResultLauncher<Intent> scannerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String barcode = result.getData().getStringExtra(ScannerActivity.EXTRA_BARCODE);
                    currentScannedBarcode = barcode;
                    showNameInputDialog(barcode);
                }
            });

    // Лаунчер для сканирования QR-кода чека
    private final ActivityResultLauncher<Intent> receiptLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> names = result.getData()
                            .getStringArrayListExtra(ReceiptScannerActivity.EXTRA_PRODUCTS);
                    ArrayList<String> prices = result.getData()
                            .getStringArrayListExtra(ReceiptScannerActivity.EXTRA_PRICES);

                    if (names != null && !names.isEmpty()) {
                        // Добавляем все товары из чека
                        for (int i = 0; i < names.size(); i++) {
                            String price = (prices != null && i < prices.size())
                                    ? prices.get(i) : "0.00";
                            productList.add(new Product(names.get(i), "Чек: " + price));
                        }

                        // Обновляем список целиком, так как добавилось много элементов
                        adapter.notifyDataSetChanged();
                        saveProducts();
                        updateEmptyView();

                        Toast.makeText(this,
                                "Добавлено товаров из чека: " + names.size(),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        gson = new Gson();
        productList = loadProducts();

        recyclerView = findViewById(R.id.recyclerView);
        tvEmpty = findViewById(R.id.tvEmpty);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter(productList, this);
        recyclerView.setAdapter(adapter);

        updateEmptyView();

        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);
        fabAdd.setOnClickListener(v -> showAddOptionsDialog());
    }

    private void updateEmptyView() {
        if (productList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private void showAddOptionsDialog() {
        String[] options = {
                "📷 Сканировать штрихкод товара",
                "🧾 Сканировать QR-код чека",
                "✏️ Добавить вручную"
        };

        new AlertDialog.Builder(this)
                .setTitle("Добавить продукт")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        // Сканирование штрихкода товара
                        scannerLauncher.launch(new Intent(MainActivity.this, ScannerActivity.class));
                    } else if (which == 1) {
                        // Сканирование QR-кода чека
                        receiptLauncher.launch(new Intent(MainActivity.this, ReceiptScannerActivity.class));
                    } else {
                        // Ручной ввод
                        currentScannedBarcode = "Без штрихкода";
                        showNameInputDialog(null);
                    }
                })
                .show();
    }

    private void showNameInputDialog(String barcode) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_product, null);
        final EditText etName = dialogView.findViewById(R.id.etName);
        final TextView tvBarcodeInfo = dialogView.findViewById(R.id.tvBarcodeInfo);

        if (barcode != null && !barcode.isEmpty()) {
            tvBarcodeInfo.setText("Штрихкод: " + barcode);
            tvBarcodeInfo.setVisibility(View.VISIBLE);
        }

        new AlertDialog.Builder(this)
                .setTitle("Новый продукт")
                .setView(dialogView)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    if (!name.isEmpty()) {
                        productList.add(new Product(name, currentScannedBarcode));
                        adapter.notifyItemInserted(productList.size() - 1);
                        saveProducts();
                        updateEmptyView();
                    } else {
                        Toast.makeText(this, "Название не может быть пустым", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    // --- Сохранение и загрузка данных ---
    private void saveProducts() {
        String json = gson.toJson(productList);
        getSharedPreferences("ShoppingList", MODE_PRIVATE)
                .edit()
                .putString("products", json)
                .apply();
    }

    private List<Product> loadProducts() {
        String json = getSharedPreferences("ShoppingList", MODE_PRIVATE)
                .getString("products", null);
        if (json != null) {
            Type type = new TypeToken<ArrayList<Product>>() {}.getType();
            return gson.fromJson(json, type);
        }
        return new ArrayList<>();
    }

    // --- Обработка кликов в списке (из интерфейса OnItemClickListener) ---
    @Override
    public void onDeleteClick(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Удалить?")
                .setMessage("Удалить \"" + productList.get(position).name + "\"?")
                .setPositiveButton("Да", (d, w) -> {
                    productList.remove(position);
                    adapter.notifyItemRemoved(position);
                    saveProducts();
                    updateEmptyView();
                })
                .setNegativeButton("Нет", null)
                .show();
    }

    @Override
    public void onCheckChanged(int position, boolean isChecked) {
        productList.get(position).isChecked = isChecked;
        saveProducts();
    }
}
package com.example.shoppinglistapp;

import android.util.Log;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class ReceiptParser {

    private static final String TAG = "ReceiptParser";

    // API для проверки чеков (альтернативные сервисы)
    private static final String[] API_ENDPOINTS = {
            "https://proverkacheka.com/api/v1/check/get",
            "https://check-online.ru/api/check"
    };

    public static class ReceiptData {
        public String date;
        public String sum;
        public String fn;
        public String docNumber;
        public String fiscalSign;
        public String operationType;
        public List<ProductItem> products = new ArrayList<>();
    }

    public static class ProductItem {
        public String name;
        public String price;
        public String quantity;
        public String sum;

        public ProductItem() {
            this.name = "";
            this.price = "0";
            this.quantity = "1";
            this.sum = "0";
        }
    }

    /**
     * Парсит QR-код чека и извлекает параметры
     */
    public static Map<String, String> parseQRCode(String qrContent) {
        Map<String, String> params = new HashMap<>();

        Log.d(TAG, "QR Content: " + qrContent);

        // Убираем префикс если есть
        String data = qrContent;
        if (data.contains("?")) {
            data = data.substring(data.indexOf("?") + 1);
        }

        // Парсим параметры вида key=value&key2=value2
        String[] pairs = data.split("&");
        for (String pair : pairs) {
            String[] keyValue = pair.split("=", 2);
            if (keyValue.length == 2) {
                String key = keyValue[0].trim();
                String value = keyValue[1].trim();
                params.put(key, value);
                Log.d(TAG, "Param: " + key + " = " + value);
            }
        }

        return params;
    }

    /**
     * Получает список товаров из чека
     */
    public static ReceiptData getReceiptProducts(Map<String, String> params) {
        ReceiptData receipt = new ReceiptData();

        String fn = params.get("fn");
        String i = params.get("i");
        String fp = params.get("fp");
        String t = params.get("t");
        String s = params.get("s");
        String n = params.get("n");

        receipt.date = t;
        receipt.sum = s;
        receipt.fn = fn;
        receipt.docNumber = i;
        receipt.fiscalSign = fp;
        receipt.operationType = n;

        // Проверяем обязательные параметры
        if (fn == null || i == null || fp == null) {
            Log.e(TAG, "Недостаточно данных в QR-коде");
            return receipt;
        }

        // Пытаемся получить данные через API
        try {
            String json = fetchReceiptData(fn, i, fp, t, s);
            if (json != null && !json.isEmpty()) {
                parseReceiptJson(json, receipt);
            }
        } catch (Exception e) {
            Log.e(TAG, "Ошибка получения данных: " + e.getMessage());
        }

        return receipt;
    }

    /**
     * Делает запрос к API для получения данных чека
     */
    private static String fetchReceiptData(String fn, String i, String fp, String t, String s) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build();

        // Формируем URL для запроса
        // Используем публичный API (может требовать регистрации)
        String url = "https://proverkacheka.com/api/v1/check/get?" +
                "fn=" + fn +
                "&i=" + i +
                "&fp=" + fp +
                "&t=" + (t != null ? t : "") +
                "&s=" + (s != null ? s : "");

        Log.d(TAG, "Request URL: " + url);

        Request request = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build();

        try {
            Response response = client.newCall(request).execute();
            ResponseBody body = response.body();
            if (body != null) {
                String json = body.string();
                Log.d(TAG, "Response: " + json);
                return json;
            }
        } catch (IOException e) {
            Log.e(TAG, "Ошибка запроса: " + e.getMessage());
        }

        return null;
    }

    /**
     * Парсит JSON ответ от API
     */
    private static void parseReceiptJson(String json, ReceiptData receipt) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();

            // Пробуем разные форматы ответа
            JsonArray items = null;

            if (root.has("items") && root.get("items").isJsonArray()) {
                items = root.getAsJsonArray("items");
            } else if (root.has("products") && root.get("products").isJsonArray()) {
                items = root.getAsJsonArray("products");
            } else if (root.has("data") && root.get("data").isJsonObject()) {
                JsonObject data = root.getAsJsonObject("data");
                if (data.has("items") && data.get("items").isJsonArray()) {
                    items = data.getAsJsonArray("items");
                }
            }

            if (items != null) {
                for (JsonElement item : items) {
                    if (item.isJsonObject()) {
                        JsonObject itemObj = item.getAsJsonObject();
                        ProductItem product = new ProductItem();

                        // Пробуем разные названия полей
                        product.name = getStringField(itemObj, "name", "productName", "название");
                        product.price = getStringField(itemObj, "price", "цена");
                        product.quantity = getStringField(itemObj, "quantity", "qty", "количество");
                        product.sum = getStringField(itemObj, "sum", "сумма");

                        if (!product.name.isEmpty()) {
                            receipt.products.add(product);
                            Log.d(TAG, "Added product: " + product.name);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Ошибка парсинга JSON: " + e.getMessage());
        }
    }

    private static String getStringField(JsonObject obj, String... fieldNames) {
        for (String fieldName : fieldNames) {
            if (obj.has(fieldName)) {
                JsonElement element = obj.get(fieldName);
                if (element.isJsonPrimitive()) {
                    return element.getAsString();
                }
            }
        }
        return "";
    }

    /**
     * Создает заглушку с общей суммой чека (если API не доступен)
     */
    public static ReceiptData createFallbackReceipt(Map<String, String> params) {
        ReceiptData receipt = new ReceiptData();
        receipt.sum = params.get("s");
        receipt.date = params.get("t");
        receipt.fn = params.get("fn");

        ProductItem item = new ProductItem();
        item.name = "Чек от " + (receipt.date != null ? receipt.date : "неизвестно");
        item.sum = receipt.sum != null ? receipt.sum : "0";
        item.price = receipt.sum != null ? receipt.sum : "0";
        item.quantity = "1";

        receipt.products.add(item);
        return receipt;
    }
}
package com.homework.csv;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;

public class CsvParser {

    private static class ColumnInfo {
        final String header;
        final List<Field> chain;
        final Class<?> leafType;
        final Field leafField;

        ColumnInfo(String header, List<Field> chain, Field leafField) {
            this.header = header;
            this.chain = chain;
            this.leafField = leafField;
            this.leafType = leafField.getType();
        }
    }

    public <T> List<T> parseFromCsv(String filename, Class<T> klass) {
        try (InputStream raw = new FileInputStream(filename);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(wrapInput(filename, raw)))) {

            String headerLine = reader.readLine();
            if (headerLine == null) return Collections.emptyList();

            String[] headers = splitCsv(headerLine);
            List<ColumnInfo> columns = collectColumns(klass);
            Map<String, ColumnInfo> byHeader = new LinkedHashMap<>();
            for (ColumnInfo c : columns) byHeader.put(c.header, c);

            List<T> result = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] values = splitCsv(line);
                T obj = klass.getDeclaredConstructor().newInstance();
                for (int i = 0; i < headers.length && i < values.length; i++) {
                    ColumnInfo col = byHeader.get(headers[i]);
                    if (col != null) setValue(obj, col, values[i].trim());
                }
                result.add(obj);
            }
            return result;

        } catch (CsvParseException e) {
            throw e;
        } catch (Exception e) {
            throw new CsvParseException("Failed to parse CSV: " + filename, e);
        }
    }

    public <T> void saveToCsv(String filename, Collection<T> collection, Class<T> klass) {
        List<ColumnInfo> columns = collectColumns(klass);

        try (OutputStream raw = new FileOutputStream(filename);
             PrintWriter writer = new PrintWriter(new BufferedWriter(
                     new OutputStreamWriter(wrapOutput(filename, raw))))) {

            StringJoiner header = new StringJoiner(",");
            for (ColumnInfo c : columns) header.add(c.header);
            writer.println(header);

            for (T obj : collection) {
                StringJoiner row = new StringJoiner(",");
                for (ColumnInfo c : columns) row.add(extractValue(obj, c));
                writer.println(row);
            }

        } catch (CsvParseException e) {
            throw e;
        } catch (Exception e) {
            throw new CsvParseException("Failed to save CSV: " + filename, e);
        }
    }

    private List<ColumnInfo> collectColumns(Class<?> klass) {
        List<ColumnInfo> result = new ArrayList<>();
        collectColumnsRec(klass, "", new ArrayList<>(), result);
        return result;
    }

    private void collectColumnsRec(Class<?> klass, String prefix,
                                   List<Field> chain, List<ColumnInfo> result) {
        for (Field f : klass.getDeclaredFields()) {
            f.setAccessible(true);
            CsvName ann = f.getAnnotation(CsvName.class);
            String localName = ann != null ? ann.value() : f.getName();
            String header = prefix.isEmpty() ? localName : prefix + "." + localName;

            if (isSimple(f.getType()) || isList(f.getType())) {
                List<Field> newChain = new ArrayList<>(chain);
                newChain.add(f);
                result.add(new ColumnInfo(header, newChain, f));
            } else {
                List<Field> newChain = new ArrayList<>(chain);
                newChain.add(f);
                collectColumnsRec(f.getType(), header, newChain, result);
            }
        }
    }

    private String extractValue(Object root, ColumnInfo col) {
        try {
            Object current = root;
            for (Field f : col.chain) {
                if (current == null) return "";
                current = f.get(current);
            }
            if (current == null) return "";
            if (current instanceof List<?> list) {
                String delim = getListDelimiter(col.leafField);
                StringJoiner sj = new StringJoiner(delim);
                for (Object elem : list) sj.add(elem == null ? "" : elem.toString());
                return sj.toString();
            }
            return current.toString();
        } catch (Exception e) {
            throw new CsvParseException("Failed to extract value for column: " + col.header, e);
        }
    }

    private void setValue(Object root, ColumnInfo col, String rawValue) {
        try {
            Object current = root;
            for (int i = 0; i < col.chain.size() - 1; i++) {
                Field f = col.chain.get(i);
                Object next = f.get(current);
                if (next == null) {
                    next = f.getType().getDeclaredConstructor().newInstance();
                    f.set(current, next);
                }
                current = next;
            }
            Field leaf = col.chain.get(col.chain.size() - 1);
            if (isList(leaf.getType())) {
                Class<?> elemType = resolveListElementType(leaf);
                String delim = getListDelimiter(leaf);
                leaf.set(current, parseList(rawValue, elemType, delim));
            } else {
                leaf.set(current, convert(rawValue, leaf.getType()));
            }
        } catch (CsvParseException e) {
            throw e;
        } catch (Exception e) {
            throw new CsvParseException("Failed to set value for column: " + col.header, e);
        }
    }

    private InputStream wrapInput(String filename, InputStream raw) throws IOException {
        if (filename.endsWith(".zip")) {
            ZipInputStream zip = new ZipInputStream(raw);
            zip.getNextEntry();
            return zip;
        }
        if (filename.endsWith(".csv.gz") || filename.endsWith(".gz")) {
            return new GZIPInputStream(raw);
        }
        return raw;
    }

    private OutputStream wrapOutput(String filename, OutputStream raw) throws IOException {
        if (filename.endsWith(".zip")) {
            String entryName = new File(filename).getName().replace(".zip", ".csv");
            ZipOutputStream zip = new ZipOutputStream(raw);
            zip.putNextEntry(new ZipEntry(entryName));
            return zip;
        }
        if (filename.endsWith(".csv.gz") || filename.endsWith(".gz")) {
            return new GZIPOutputStream(raw);
        }
        return raw;
    }

    private boolean isSimple(Class<?> type) {
        return type == String.class
                || type == int.class     || type == Integer.class
                || type == long.class    || type == Long.class
                || type == double.class  || type == Double.class
                || type == boolean.class || type == Boolean.class;
    }

    private boolean isList(Class<?> type) {
        return List.class.isAssignableFrom(type);
    }

    private Class<?> resolveListElementType(Field f) {
        Type generic = f.getGenericType();
        if (generic instanceof ParameterizedType pt) {
            return (Class<?>) pt.getActualTypeArguments()[0];
        }
        return String.class;
    }

    private String getListDelimiter(Field f) {
        CsvCollection ann = f.getAnnotation(CsvCollection.class);
        return ann != null ? ann.delimiter() : "|";
    }

    private Object convert(String value, Class<?> type) {
        if (type == String.class)                            return value;
        if (type == int.class    || type == Integer.class)   return Integer.parseInt(value);
        if (type == long.class   || type == Long.class)      return Long.parseLong(value);
        if (type == double.class || type == Double.class)    return Double.parseDouble(value);
        if (type == boolean.class || type == Boolean.class)  return Boolean.parseBoolean(value);
        throw new CsvParseException("Unsupported field type: " + type.getName());
    }

    private List<Object> parseList(String value, Class<?> elemType, String delimiter) {
        List<Object> list = new ArrayList<>();
        if (value == null || value.isBlank()) return list;
        for (String part : value.split(Pattern.quote(delimiter), -1)) {
            list.add(convert(part.trim(), elemType));
        }
        return list;
    }

    private String[] splitCsv(String line) {
        String[] parts = line.split(",", -1);
        for (int i = 0; i < parts.length; i++) parts[i] = parts[i].trim();
        return parts;
    }
}

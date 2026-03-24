import java.io.*;
import java.util.*;

// ==================== ENUM CLASSES ====================
enum DataType {
    INTEGER,
    TEXT,
    FLOAT
}

// ==================== BST NODE CLASS ====================
class BSTNode implements Serializable {
    private static final long serialVersionUID = 1L;
    Comparable key;
    long recordPosition;  // Position in the data file (points to record start marker)
    BSTNode left, right;

    public BSTNode(Comparable key, long recordPosition) {
        this.key = key;
        this.recordPosition = recordPosition;
        left = right = null;
    }
}

// ==================== BST INDEX CLASS ====================
class BSTIndex implements Serializable {
    private static final long serialVersionUID = 1L;
    private BSTNode root;
    private String tableName;
    private String keyAttribute;
    private int size;

    public BSTIndex(String tableName, String keyAttribute) {
        this.tableName = tableName;
        this.keyAttribute = keyAttribute;
        this.root = null;
        this.size = 0;
    }

    public void insert(Comparable key, long recordPosition) {
        root = insertRec(root, key, recordPosition);
        size++;
    }

    private BSTNode insertRec(BSTNode root, Comparable key, long recordPosition) {
        if (root == null) {
            return new BSTNode(key, recordPosition);
        }

        int cmp = compareKeys(key, root.key);
        if (cmp < 0) {
            root.left = insertRec(root.left, key, recordPosition);
        } else if (cmp > 0) {
            root.right = insertRec(root.right, key, recordPosition);
        } else {
            // Duplicate key - update position
            root.recordPosition = recordPosition;
        }

        return root;
    }

    public Long search(Comparable key) {
        return searchRec(root, key);
    }

    private Long searchRec(BSTNode root, Comparable key) {
        if (root == null) {
            return null;
        }

        int cmp = compareKeys(key, root.key);
        if (cmp == 0) {
            return root.recordPosition;
        } else if (cmp < 0) {
            return searchRec(root.left, key);
        } else {
            return searchRec(root.right, key);
        }
    }

    public List<Long> inOrderTraversal() {
        List<Long> positions = new ArrayList<>();
        inOrderRec(root, positions);
        return positions;
    }

    private void inOrderRec(BSTNode root, List<Long> positions) {
        if (root != null) {
            inOrderRec(root.left, positions);
            positions.add(root.recordPosition);
            inOrderRec(root.right, positions);
        }
    }

    @SuppressWarnings("unchecked")
    private int compareKeys(Comparable key1, Comparable key2) {
        if (key1 instanceof String && key2 instanceof String) {
            return ((String) key1).compareToIgnoreCase((String) key2);
        }
        return key1.compareTo(key2);
    }

    public int getSize() {
        return size;
    }
}

// ==================== RECORD CLASS ====================
class Record implements Serializable {
    private static final long serialVersionUID = 1L;
    private Map<String, Object> values;

    public Record() {
        values = new HashMap<>();
    }

    public void setValue(String attribute, Object value) {
        values.put(attribute.toLowerCase(), value);
    }

    public Object getValue(String attribute) {
        return values.get(attribute.toLowerCase());
    }

    public Map<String, Object> getValues() {
        return values;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Object value : values.values()) {
            if (!first) sb.append(", ");
            first = false;
            if (value instanceof String) {
                sb.append("\"").append(value).append("\"");
            } else {
                sb.append(value);
            }
        }
        return sb.toString();
    }
}

// ==================== ATTRIBUTE CLASS ====================
class Attribute implements Serializable {
    private static final long serialVersionUID = 1L;
    private String name;
    private DataType type;
    private boolean isPrimaryKey;

    public Attribute(String name, DataType type, boolean isPrimaryKey) {
        this.name = name.toLowerCase();
        this.type = type;
        this.isPrimaryKey = isPrimaryKey;
    }

    public String getName() {
        return name;
    }

    public DataType getType() {
        return type;
    }

    public boolean isPrimaryKey() {
        return isPrimaryKey;
    }

    public Object parseValue(String value) throws Exception {
        value = value.trim();

        // Remove quotes for string constants
        if (value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
            if (type == DataType.TEXT) {
                return value;
            } else {
                throw new Exception("String value not allowed for " + type);
            }
        }

        switch (type) {
            case INTEGER:
                try {
                    return Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    throw new Exception("Invalid integer: " + value);
                }
            case FLOAT:
                try {
                    return Double.parseDouble(value);
                } catch (NumberFormatException e) {
                    throw new Exception("Invalid float: " + value);
                }
            case TEXT:
                return value;
            default:
                throw new Exception("Unknown data type");
        }
    }

    @Override
    public String toString() {
        return name + " " + type;
    }
}

// ==================== CONDITION CLASS ====================
class Condition {
    private String leftAttr;
    private String operator;
    private String rightValue;
    private boolean isConstant;

    public Condition(String leftAttr, String operator, String right, boolean isConstant) {
        this.leftAttr = leftAttr.toLowerCase();
        this.operator = operator;
        this.rightValue = right;
        this.isConstant = isConstant;
    }

    public boolean evaluate(Record record, List<Attribute> attributes) throws Exception {
        Object leftVal = record.getValue(leftAttr);
        if (leftVal == null) return false;

        Object rightVal;
        if (isConstant) {
            // For string constants, remove quotes if present
            String constValue = rightValue;
            if (constValue.startsWith("\"") && constValue.endsWith("\"")) {
                constValue = constValue.substring(1, constValue.length() - 1);
            }

            // Find attribute type for left to parse constant correctly
            Attribute leftAttrObj = null;
            for (Attribute attr : attributes) {
                if (attr.getName().equals(leftAttr)) {
                    leftAttrObj = attr;
                    break;
                }
            }
            if (leftAttrObj == null) return false;

            // Parse the constant according to the attribute type
            rightVal = leftAttrObj.parseValue(constValue);
        } else {
            rightVal = record.getValue(rightValue.toLowerCase());
            if (rightVal == null) return false;
        }

        return compareValues(leftVal, rightVal, operator);
    }

    @SuppressWarnings("unchecked")
    private boolean compareValues(Object left, Object right, String op) {
        // Handle string comparisons case-insensitively
        if (left instanceof String && right instanceof String) {
            String leftStr = (String) left;
            String rightStr = (String) right;
            int cmp = leftStr.compareToIgnoreCase(rightStr);

            switch (op) {
                case "=": return cmp == 0;
                case "!=": return cmp != 0;
                case "<": return cmp < 0;
                case ">": return cmp > 0;
                case "<=": return cmp <= 0;
                case ">=": return cmp >= 0;
                default: return false;
            }
        }

        // Handle numeric comparisons
        if (left instanceof Number && right instanceof Number) {
            double leftNum = ((Number) left).doubleValue();
            double rightNum = ((Number) right).doubleValue();

            switch (op) {
                case "=": return Math.abs(leftNum - rightNum) < 0.000001;
                case "!=": return Math.abs(leftNum - rightNum) >= 0.000001;
                case "<": return leftNum < rightNum;
                case ">": return leftNum > rightNum;
                case "<=": return leftNum <= rightNum;
                case ">=": return leftNum >= rightNum;
                default: return false;
            }
        }

        return false;
    }

    public boolean isKeyCondition(String primaryKey) {
        return primaryKey != null &&
                leftAttr.equals(primaryKey) &&
                operator.equals("=") &&
                isConstant;
    }

    public Object getConstantValue() throws Exception {
        if (!isConstant) return null;
        String constValue = rightValue;
        if (constValue.startsWith("\"") && constValue.endsWith("\"")) {
            constValue = constValue.substring(1, constValue.length() - 1);
        }
        return constValue;
    }
}

// ==================== LET SELECT RESULT CLASS ====================
class LetSelectResult {
    List<String> attributeNames;
    List<Record> records;
    Map<String, DataType> attributeTypes;

    public LetSelectResult(List<String> attributeNames, List<Record> records, Map<String, DataType> attributeTypes) {
        this.attributeNames = attributeNames;
        this.records = records;
        this.attributeTypes = attributeTypes;
    }
}

// ==================== TABLE CLASS ====================
class Table implements Serializable {
    private static final long serialVersionUID = 1L;
    private String name;
    private List<Attribute> attributes;
    private String primaryKey;
    private transient RandomAccessFile dataFile;
    private BSTIndex index;
    private String dataFileName;
    private String indexFileName;
    private int recordCount;

    public Table(String name, List<String> attrTokens) throws Exception {
        this.name = name.toLowerCase();
        this.attributes = new ArrayList<>();
        this.recordCount = 0;
        parseAttributes(attrTokens);

        // Create file names
        this.dataFileName = name + ".dat";
        this.indexFileName = name + ".idx";

        // Initialize files
        initFiles();
    }

    public Record getRecordAtPosition(long position) throws Exception {
        return readRecordAtPosition(position);
    }


    private void initFiles() throws Exception {
        // Create or open data file
        dataFile = new RandomAccessFile(dataFileName, "rw");

        // Write header if file is new
        if (dataFile.length() == 0) {
            writeHeader();
        }

        // Load or create index
        loadIndex();
    }

    private void writeHeader() throws Exception {
        // Write number of attributes (4 bytes)
        dataFile.writeInt(attributes.size());

        // Write attribute information
        for (Attribute attr : attributes) {
            dataFile.writeUTF(attr.getName());
            dataFile.writeInt(attr.getType().ordinal());
            dataFile.writeBoolean(attr.isPrimaryKey());
        }

        // Write record count (4 bytes)
        dataFile.writeInt(0);
    }

    private void loadIndex() throws Exception {
        File idxFile = new File(indexFileName);
        if (idxFile.exists()) {
            // Load existing index
            try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(idxFile))) {
                index = (BSTIndex) ois.readObject();
            }
        } else {
            // Create new index if table has primary key
            if (primaryKey != null) {
                index = new BSTIndex(name, primaryKey);
                rebuildIndexFromData();
            }
        }
    }

    private void rebuildIndexFromData() throws Exception {
        if (primaryKey == null) return;

        long currentPos = getFirstRecordPosition();

        while (currentPos < dataFile.length()) {
            dataFile.seek(currentPos);
            try {
                Record record = readRecordAtCurrentPosition();
                if (record != null) {
                    Object keyValue = record.getValue(primaryKey);
                    if (keyValue instanceof Comparable) {
                        index.insert((Comparable) keyValue, currentPos);
                    }
                }
                currentPos = dataFile.getFilePointer();
            } catch (Exception e) {
                break;
            }
        }
    }

    private long getFirstRecordPosition() throws Exception {
        dataFile.seek(0);

        // Read number of attributes
        int numAttrs = dataFile.readInt();

        // Skip attribute definitions
        for (int i = 0; i < numAttrs; i++) {
            dataFile.readUTF(); // name
            dataFile.readInt(); // type ordinal
            dataFile.readBoolean(); // isPrimaryKey
        }

        // Skip record count
        dataFile.readInt();

        // Return position of first record
        return dataFile.getFilePointer();
    }

    private void parseAttributes(List<String> tokens) throws Exception {
        for (int i = 0; i < tokens.size(); i++) {
            String attrName = tokens.get(i);
            if (!isValidIdentifier(attrName)) {
                throw new Exception("Invalid attribute name: " + attrName);
            }

            i++;
            if (i >= tokens.size()) {
                throw new Exception("Missing data type for attribute " + attrName);
            }

            String dataType = tokens.get(i).toUpperCase();
            DataType type;

            switch (dataType) {
                case "INTEGER":
                    type = DataType.INTEGER;
                    break;
                case "TEXT":
                    type = DataType.TEXT;
                    break;
                case "FLOAT":
                    type = DataType.FLOAT;
                    break;
                default:
                    throw new Exception("Invalid data type: " + dataType);
            }

            boolean isPrimaryKey = false;

            // Check for PRIMARY KEY keyword
            if (i + 1 < tokens.size() && tokens.get(i + 1).toUpperCase().equals("PRIMARY") &&
                    i + 2 < tokens.size() && tokens.get(i + 2).toUpperCase().equals("KEY")) {

                if (!attributes.isEmpty()) {
                    throw new Exception("PRIMARY KEY must be on first attribute");
                }

                isPrimaryKey = true;
                i += 2; // Skip "PRIMARY" and "KEY"
            }

            Attribute attr = new Attribute(attrName, type, isPrimaryKey);
            attributes.add(attr);

            if (isPrimaryKey) {
                if (primaryKey != null) {
                    throw new Exception("Multiple PRIMARY KEY attributes not allowed");
                }
                primaryKey = attrName.toLowerCase();
            }

            // Check for comma
            if (i + 1 < tokens.size() && tokens.get(i + 1).equals(",")) {
                i++; // Skip comma
            }
        }

        if (attributes.isEmpty()) {
            throw new Exception("Table must have at least one attribute");
        }
    }

    private boolean isValidIdentifier(String identifier) {
        if (identifier == null || identifier.isEmpty() || identifier.length() > 19) {
            return false;
        }

        char firstChar = identifier.charAt(0);
        if (!Character.isLetter(firstChar)) {
            return false;
        }

        for (int i = 1; i < identifier.length(); i++) {
            char c = identifier.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') {
                return false;
            }
        }

        return true;
    }

    public void insert(List<String> valueTokens) throws Exception {
        if (valueTokens.size() != attributes.size()) {
            throw new Exception("Expected " + attributes.size() + " values, got " + valueTokens.size());
        }

        Record record = new Record();

        // Parse and validate each value
        for (int i = 0; i < attributes.size(); i++) {
            Attribute attr = attributes.get(i);
            String valueStr = valueTokens.get(i);

            Object parsedValue = attr.parseValue(valueStr);
            record.setValue(attr.getName(), parsedValue);
        }

        // Check primary key constraint
        if (primaryKey != null) {
            Object keyValue = record.getValue(primaryKey);

            // Check if key already exists
            if (index != null && index.search((Comparable) keyValue) != null) {
                throw new Exception("Duplicate primary key value: " + keyValue);
            }

            // Check entity integrity (NOT NULL)
            if (keyValue == null) {
                throw new Exception("Primary key cannot be null");
            }
        }

        // Write record to file
        long position = writeRecord(record);

        // Update index if primary key exists
        if (primaryKey != null && index != null) {
            Object keyValue = record.getValue(primaryKey);
            index.insert((Comparable) keyValue, position);
            saveIndex();
        }

        recordCount++;
        updateRecordCount();
        System.out.println("1 record inserted");
    }

    private long writeRecord(Record record) throws Exception {
        // Seek to end of file
        long position = dataFile.length();
        dataFile.seek(position);

        // Write record marker - THIS is the record start position we'll store in index
        dataFile.writeByte(0x01); // Record start marker

        // Write each attribute value
        for (Attribute attr : attributes) {
            Object value = record.getValue(attr.getName());

            switch (attr.getType()) {
                case INTEGER:
                    dataFile.writeInt((Integer) value);
                    break;
                case FLOAT:
                    dataFile.writeDouble((Double) value);
                    break;
                case TEXT:
                    String strValue = (String) value;
                    if (strValue.length() > 100) {
                        strValue = strValue.substring(0, 100);
                    }
                    dataFile.writeUTF(strValue);
                    break;
            }
        }

        // Write record end marker
        dataFile.writeByte(0x02);

        return position; // Return the position of the start marker
    }

    public Record readRecordAtPosition(long position) throws Exception {
        dataFile.seek(position);
        return readRecordAtCurrentPosition();
    }

    private Record readRecordAtCurrentPosition() throws Exception {
        // Check record marker
        byte marker;
        try {
            marker = dataFile.readByte();
        } catch (EOFException e) {
            return null;
        }

        if (marker != 0x01) {
            return null;
        }

        Record record = new Record();

        // Read each attribute value
        for (Attribute attr : attributes) {
            switch (attr.getType()) {
                case INTEGER:
                    record.setValue(attr.getName(), dataFile.readInt());
                    break;
                case FLOAT:
                    record.setValue(attr.getName(), dataFile.readDouble());
                    break;
                case TEXT:
                    record.setValue(attr.getName(), dataFile.readUTF());
                    break;
            }
        }

        // Check end marker
        try {
            marker = dataFile.readByte();
            if (marker != 0x02) {
                throw new Exception("Corrupted record: missing end marker");
            }
        } catch (EOFException e) {
            throw new Exception("Corrupted record: EOF before end marker");
        }

        return record;
    }

    private void updateRecordCount() throws Exception {
        long currentPos = dataFile.getFilePointer();

        dataFile.seek(0);
        int numAttrs = dataFile.readInt();

        // Skip attribute definitions
        for (int i = 0; i < numAttrs; i++) {
            dataFile.readUTF();
            dataFile.readInt();
            dataFile.readBoolean();
        }

        // Update record count
        dataFile.writeInt(recordCount);

        // Return to previous position
        dataFile.seek(currentPos);
    }

    private void saveIndex() throws Exception {
        if (index != null) {
            try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(indexFileName))) {
                oos.writeObject(index);
            }
        }
    }

    public void select(List<String> attributeNames, Condition whereCondition) throws Exception {
        List<Record> results = new ArrayList<>();
        List<Long> recordPositions;

        // Determine access path based on where condition and primary key
        if (whereCondition != null && whereCondition.isKeyCondition(primaryKey)) {
            // Use index for primary key equality
            Object keyValue = whereCondition.getConstantValue();
            Attribute keyAttr = getAttribute(primaryKey);
            Object parsedKey = keyAttr.parseValue(keyValue.toString());
            Long position = index.search((Comparable) parsedKey);
            if (position != null) {
                recordPositions = new ArrayList<>();
                recordPositions.add(position);
            } else {
                recordPositions = new ArrayList<>();
            }
        } else if (primaryKey != null && index != null) {
            // Use in-order traversal for non-key conditions
            recordPositions = index.inOrderTraversal();
        } else {
            // No primary key - just scan all records in file order
            recordPositions = getAllRecordPositions();
        }

        // Retrieve and filter records
        for (Long pos : recordPositions) {
            try {
                Record record = readRecordAtPosition(pos);
                if (record != null) {
                    if (whereCondition == null || whereCondition.evaluate(record, attributes)) {
                        results.add(record);
                    }
                }
            } catch (Exception e) {
                // Skip corrupted records
            }
        }

        // Display results
        displayRecords(results, attributeNames);
    }

    public List<Long> getAllRecordPositions() throws Exception {
        List<Long> positions = new ArrayList<>();
        long currentPos = getFirstRecordPosition();

        while (currentPos < dataFile.length()) {
            dataFile.seek(currentPos);

            try {
                byte marker = dataFile.readByte();
                if (marker == 0x01) { // Only add active records
                    positions.add(currentPos);

                    // Skip to next record
                    for (Attribute attr : attributes) {
                        switch (attr.getType()) {
                            case INTEGER:
                                dataFile.readInt();
                                break;
                            case FLOAT:
                                dataFile.readDouble();
                                break;
                            case TEXT:
                                dataFile.readUTF();
                                break;
                        }
                    }

                    // Check end marker
                    marker = dataFile.readByte();
                    if (marker != 0x02) {
                        break;
                    }

                    currentPos = dataFile.getFilePointer();
                } else if (marker == 0x00) {
                    // Deleted record - skip it
                    for (Attribute attr : attributes) {
                        switch (attr.getType()) {
                            case INTEGER:
                                dataFile.readInt();
                                break;
                            case FLOAT:
                                dataFile.readDouble();
                                break;
                            case TEXT:
                                dataFile.readUTF();
                                break;
                        }
                    }
                    dataFile.readByte(); // Skip end marker
                    currentPos = dataFile.getFilePointer();
                } else {
                    currentPos++;
                }
            } catch (EOFException e) {
                break;
            }
        }

        return positions;
    }

    public void displayRecords(List<Record> records, List<String> attributeNames) {
        if (records.isEmpty()) {
            System.out.println("Nothing found");
            return;
        }

        // Determine which attributes to display
        List<String> displayAttrs;
        if (attributeNames.size() == 1 && attributeNames.get(0).equals("*")) {
            // Show all attributes
            displayAttrs = new ArrayList<>();
            for (Attribute attr : attributes) {
                displayAttrs.add(attr.getName());
            }
        } else {
            displayAttrs = attributeNames;
        }

        // Display header
        for (int i = 0; i < displayAttrs.size(); i++) {
            if (i > 0) System.out.print(" | ");
            System.out.print(displayAttrs.get(i).toUpperCase());
        }
        System.out.println();
        System.out.println("-".repeat(50));

        // Display records
        int rowNum = 1;
        for (Record record : records) {
            System.out.print(rowNum + ". ");
            for (int i = 0; i < displayAttrs.size(); i++) {
                if (i > 0) System.out.print(" | ");
                Object value = record.getValue(displayAttrs.get(i));
                if (value == null) {
                    System.out.print("null");
                } else if (value instanceof String) {
                    System.out.print("\"" + value + "\"");
                } else {
                    System.out.print(value);
                }
            }
            System.out.println();
            rowNum++;
        }
    }

    public int delete(Condition whereCondition) throws Exception {
        List<Long> recordsToDelete = new ArrayList<>();
        List<Long> recordPositions;

        // If no WHERE clause, delete all records
        if (whereCondition == null) {
            // Delete all records and clear the table
            dataFile.setLength(getFirstRecordPosition()); // Truncate file after header
            int deletedCount = recordCount;
            recordCount = 0;
            updateRecordCount();

            // Clear the index if it exists
            if (index != null) {
                index = new BSTIndex(name, primaryKey);
                saveIndex();
            }

            return deletedCount;
        }

        // Determine access path based on where condition and primary key
        if (whereCondition.isKeyCondition(primaryKey)) {
            // Use index for primary key equality
            Object keyValue = whereCondition.getConstantValue();
            Attribute keyAttr = getAttribute(primaryKey);
            Object parsedKey = keyAttr.parseValue(keyValue.toString());
            Long position = index.search((Comparable) parsedKey);
            if (position != null) {
                recordsToDelete.add(position);
            }
        } else if (primaryKey != null && index != null) {
            // Use in-order traversal for non-key conditions
            recordPositions = index.inOrderTraversal();

            // Check each record against condition
            for (Long pos : recordPositions) {
                Record record = readRecordAtPosition(pos);
                if (record != null && whereCondition.evaluate(record, attributes)) {
                    recordsToDelete.add(pos);
                }
            }
        } else {
            // No primary key - scan all records
            recordPositions = getAllRecordPositions();

            for (Long pos : recordPositions) {
                Record record = readRecordAtPosition(pos);
                if (record != null && whereCondition.evaluate(record, attributes)) {
                    recordsToDelete.add(pos);
                }
            }
        }

        // Delete the records (mark as deleted)
        int deletedCount = 0;
        for (Long pos : recordsToDelete) {
            if (deleteRecordAtPosition(pos)) {
                deletedCount++;
            }
        }

        // If records were deleted, compact file and rebuild index
        if (deletedCount > 0) {
            compactFile();
            recordCount -= deletedCount;
            updateRecordCount();

            // Rebuild index
            if (index != null) {
                index = new BSTIndex(name, primaryKey);
                rebuildIndexFromData();
                saveIndex();
            }
        }

        return deletedCount;
    }

    private boolean deleteRecordAtPosition(long position) throws Exception {
        dataFile.seek(position);
        byte marker = dataFile.readByte();

        if (marker != 0x01) {
            return false; // Not a valid record start
        }

        // Mark as deleted (change marker to 0x00)
        dataFile.seek(position);
        dataFile.writeByte(0x00); // Deleted marker

        return true;
    }

    private void compactFile() throws Exception {
        // Create a temporary file
        String tempFileName = name + "_temp.dat";
        RandomAccessFile tempFile = new RandomAccessFile(tempFileName, "rw");

        // Copy header to temp file
        dataFile.seek(0);
        byte[] header = new byte[(int) getFirstRecordPosition()];
        dataFile.readFully(header);
        tempFile.write(header);

        // Copy only active records (marker 0x01)
        List<Long> activePositions = getAllRecordPositions();
        for (Long pos : activePositions) {
            dataFile.seek(pos);

            // Read the entire record
            byte marker = dataFile.readByte();
            if (marker != 0x01) continue;

            // Write marker
            tempFile.writeByte(0x01);

            // Copy attribute values
            for (Attribute attr : attributes) {
                switch (attr.getType()) {
                    case INTEGER:
                        tempFile.writeInt(dataFile.readInt());
                        break;
                    case FLOAT:
                        tempFile.writeDouble(dataFile.readDouble());
                        break;
                    case TEXT:
                        tempFile.writeUTF(dataFile.readUTF());
                        break;
                }
            }

            tempFile.writeByte(0x02); // Write end marker
        }

        // Close and replace files
        tempFile.close();
        dataFile.close();

        // Rename temp file to original
        new File(tempFileName).renameTo(new File(dataFileName));

        // Reopen data file
        dataFile = new RandomAccessFile(dataFileName, "rw");
    }

    public int update(Map<String, String> setClauses, Condition whereCondition) throws Exception {
        List<Long> recordsToUpdate = new ArrayList<>();
        List<Long> recordPositions;

        // Parse set clauses to get new values
        Map<String, Object> newValues = new HashMap<>();
        for (Map.Entry<String, String> clause : setClauses.entrySet()) {
            String attrName = clause.getKey().toLowerCase();
            String valueStr = clause.getValue();

            Attribute attr = getAttribute(attrName);
            if (attr == null) {
                throw new Exception("Unknown attribute: " + attrName);
            }

            Object parsedValue = attr.parseValue(valueStr);
            newValues.put(attrName, parsedValue);
        }

        // Check if updating primary key
        boolean updatingPrimaryKey = primaryKey != null && newValues.containsKey(primaryKey);

        // Determine which records to update
        if (whereCondition == null) {
            // Update all records
            recordPositions = getAllRecordPositions();
            recordsToUpdate.addAll(recordPositions);
        } else if (whereCondition.isKeyCondition(primaryKey)) {
            // Use index for primary key equality
            Object keyValue = whereCondition.getConstantValue();
            Attribute keyAttr = getAttribute(primaryKey);
            Object parsedKey = keyAttr.parseValue(keyValue.toString());
            Long position = index.search((Comparable) parsedKey);
            if (position != null) {
                recordsToUpdate.add(position);
            }
        } else if (primaryKey != null && index != null) {
            // Use in-order traversal for non-key conditions
            recordPositions = index.inOrderTraversal();

            for (Long pos : recordPositions) {
                Record record = readRecordAtPosition(pos);
                if (record != null && whereCondition.evaluate(record, attributes)) {
                    recordsToUpdate.add(pos);
                }
            }
        } else {
            // No primary key - scan all records
            recordPositions = getAllRecordPositions();

            for (Long pos : recordPositions) {
                Record record = readRecordAtPosition(pos);
                if (record != null && whereCondition.evaluate(record, attributes)) {
                    recordsToUpdate.add(pos);
                }
            }
        }

        // Update records
        int updatedCount = 0;
        for (Long pos : recordsToUpdate) {
            if (updateRecordAtPosition(pos, newValues, updatingPrimaryKey)) {
                updatedCount++;
            }
        }

        // If primary key was updated, rebuild index
        if (updatingPrimaryKey && updatedCount > 0 && index != null) {
            index = new BSTIndex(name, primaryKey);
            rebuildIndexFromData();
            saveIndex();
        }

        return updatedCount;
    }

    private boolean updateRecordAtPosition(long position, Map<String, Object> newValues, boolean updatingPrimaryKey) throws Exception {
        // Read the current record
        Record record = readRecordAtPosition(position);
        if (record == null) {
            return false;
        }

        // Check primary key constraint if updating primary key
        if (updatingPrimaryKey) {
            Object newKeyValue = newValues.get(primaryKey);

            // Check if new key already exists (and it's not the same record)
            Long existingPos = index.search((Comparable) newKeyValue);
            if (existingPos != null && existingPos != position) {
                throw new Exception("Duplicate primary key value: " + newKeyValue);
            }
        }

        // Update the record values
        for (Map.Entry<String, Object> entry : newValues.entrySet()) {
            record.setValue(entry.getKey(), entry.getValue());
        }

        // Write the updated record (mark as deleted and append new version)
        deleteRecordAtPosition(position); // Mark old record as deleted
        long newPosition = writeRecord(record); // Write new version

        // Update index with new position if primary key exists and wasn't updated
        if (primaryKey != null && index != null && !updatingPrimaryKey) {
            Object keyValue = record.getValue(primaryKey);
            index.insert((Comparable) keyValue, newPosition);
            saveIndex();
        }

        return true;
    }

    public void renameAttributes(List<String> newAttrNames) throws Exception {
        if (newAttrNames.size() != attributes.size()) {
            throw new Exception("Number of new attribute names (" + newAttrNames.size() +
                    ") does not match existing attributes (" + attributes.size() + ")");
        }

        // Validate new attribute names
        for (String newName : newAttrNames) {
            if (!isValidIdentifier(newName)) {
                throw new Exception("Invalid attribute name: " + newName);
            }
        }

        // Check for duplicates
        Set<String> uniqueNames = new HashSet<>(newAttrNames);
        if (uniqueNames.size() != newAttrNames.size()) {
            throw new Exception("Duplicate attribute names in RENAME list");
        }

        // Update attribute names
        String oldPrimaryKey = primaryKey;
        primaryKey = null;

        List<Attribute> newAttributes = new ArrayList<>();
        for (int i = 0; i < attributes.size(); i++) {
            Attribute oldAttr = attributes.get(i);
            String newName = newAttrNames.get(i).toLowerCase();

            boolean isPK = oldAttr.isPrimaryKey();
            Attribute newAttr = new Attribute(newName, oldAttr.getType(), isPK);
            newAttributes.add(newAttr);

            if (isPK) {
                primaryKey = newName;
            }
        }

        // Update the table header in the data file
        long currentPos = dataFile.getFilePointer();
        dataFile.seek(0);
        dataFile.writeInt(newAttributes.size());

        for (Attribute attr : newAttributes) {
            dataFile.writeUTF(attr.getName());
            dataFile.writeInt(attr.getType().ordinal());
            dataFile.writeBoolean(attr.isPrimaryKey());
        }

        // Preserve record count
        dataFile.writeInt(recordCount);

        // Update attributes list
        attributes = newAttributes;

        // Update index if primary key changed
        if (primaryKey != null && !primaryKey.equals(oldPrimaryKey) && index != null) {
            index = new BSTIndex(name, primaryKey);
            rebuildIndexFromData();
            saveIndex();
        }

        // Return to previous position
        dataFile.seek(currentPos);
    }

    public void selectAggregate(String function, String attribute, Condition whereCondition) throws Exception {
        List<Record> records;
        List<Long> recordPositions;

        // Get records based on primary key and condition
        if (whereCondition != null && whereCondition.isKeyCondition(primaryKey)) {
            Object keyValue = whereCondition.getConstantValue();
            Attribute keyAttr = getAttribute(primaryKey);
            Object parsedKey = keyAttr.parseValue(keyValue.toString());
            Long position = index.search((Comparable) parsedKey);
            recordPositions = position != null ? Collections.singletonList(position) : new ArrayList<>();
        } else if (primaryKey != null && index != null) {
            recordPositions = index.inOrderTraversal();
        } else {
            recordPositions = getAllRecordPositions();
        }

        records = new ArrayList<>();
        for (Long pos : recordPositions) {
            Record record = readRecordAtPosition(pos);
            if (record != null) {
                if (whereCondition == null || whereCondition.evaluate(record, attributes)) {
                    records.add(record);
                }
            }
        }

        // Compute aggregate
        switch (function.toUpperCase()) {
            case "COUNT":
                if (attribute.equalsIgnoreCase("*")) {
                    System.out.println("COUNT");
                    System.out.println("-".repeat(50));
                    System.out.println("1. " + records.size());
                } else {
                    int count = 0;
                    for (Record record : records) {
                        Object val = record.getValue(attribute);
                        if (val != null) {
                            count++;
                        }
                    }
                    System.out.println("COUNT(" + attribute + ")");
                    System.out.println("-".repeat(50));
                    System.out.println("1. " + count);
                }
                break;

            case "MIN":
                Object min = null;
                for (Record record : records) {
                    Object val = record.getValue(attribute);
                    if (val != null) {
                        if (min == null || compareValues(val, min, "<")) {
                            min = val;
                        }
                    }
                }
                System.out.println("MIN(" + attribute + ")");
                System.out.println("-".repeat(50));
                if (min instanceof String) {
                    System.out.println("1. \"" + min + "\"");
                } else {
                    System.out.println("1. " + min);
                }
                break;

            case "MAX":
                Object max = null;
                for (Record record : records) {
                    Object val = record.getValue(attribute);
                    if (val != null) {
                        if (max == null || compareValues(val, max, ">")) {
                            max = val;
                        }
                    }
                }
                System.out.println("MAX(" + attribute + ")");
                System.out.println("-".repeat(50));
                if (max instanceof String) {
                    System.out.println("1. \"" + max + "\"");
                } else {
                    System.out.println("1. " + max);
                }
                break;

            case "AVG":
                if (attribute.equalsIgnoreCase("*")) {
                    throw new Exception("AVG cannot be used with *");
                }

                // Check if attribute is numeric
                Attribute attr = getAttribute(attribute);
                if (attr == null) {
                    throw new Exception("Unknown attribute: " + attribute);
                }
                if (attr.getType() == DataType.TEXT) {
                    throw new Exception("AVG cannot be used with TEXT attribute");
                }

                double sum = 0;
                int count = 0;
                for (Record record : records) {
                    Object val = record.getValue(attribute);
                    if (val != null) {
                        sum += ((Number) val).doubleValue();
                        count++;
                    }
                }
                double avg = count > 0 ? sum / count : 0;
                System.out.println("AVG(" + attribute + ")");
                System.out.println("-".repeat(50));
                System.out.println("1. " + avg);
                break;

            default:
                throw new Exception("Unknown aggregate function: " + function);
        }
    }

    @SuppressWarnings("unchecked")
    private boolean compareValues(Object left, Object right, String op) {
        if (left instanceof String && right instanceof String) {
            String leftStr = (String) left;
            String rightStr = (String) right;
            int cmp = leftStr.compareToIgnoreCase(rightStr);
            switch (op) {
                case "<": return cmp < 0;
                case ">": return cmp > 0;
                default: return false;
            }
        }
        if (left instanceof Number && right instanceof Number) {
            double leftNum = ((Number) left).doubleValue();
            double rightNum = ((Number) right).doubleValue();
            switch (op) {
                case "<": return leftNum < rightNum;
                case ">": return leftNum > rightNum;
                default: return false;
            }
        }
        return false;
    }

    public BSTIndex getIndex() {
        return index;
    }

    public void describe() {
        System.out.println(name.toUpperCase());
        for (Attribute attr : attributes) {
            System.out.print("  " + attr.getName() + ": " + attr.getType());
            if (attr.isPrimaryKey()) {
                System.out.print(" PRIMARY KEY");
            }
            System.out.println();
        }
    }

    public String getName() {
        return name;
    }

    public List<Attribute> getAttributes() {
        return attributes;
    }

    public String getPrimaryKey() {
        return primaryKey;
    }

    public Attribute getAttribute(String name) {
        String searchName = name.toLowerCase();
        for (Attribute attr : attributes) {
            if (attr.getName().equals(searchName)) {
                return attr;
            }
        }
        return null;
    }

    public void close() throws Exception {
        if (dataFile != null) {
            dataFile.close();
        }
        saveIndex();
    }
}

// ==================== DATABASE CLASS ====================
class Database implements Serializable {
    private static final long serialVersionUID = 1L;
    private String name;
    private Map<String, Table> tables;

    public Database(String name) {
        this.name = name;
        this.tables = new HashMap<>();
    }

    public void createTable(String tableName, List<String> attrTokens) throws Exception {
        if (tables.containsKey(tableName.toLowerCase())) {
            throw new Exception("Table " + tableName + " already exists");
        }

        Table table = new Table(tableName, attrTokens);
        tables.put(tableName.toLowerCase(), table);
        System.out.println("Table " + tableName + " created");
    }

    public Table getTable(String tableName) throws Exception {
        Table table = tables.get(tableName.toLowerCase());
        if (table == null) {
            throw new Exception("Table " + tableName + " does not exist");
        }
        return table;
    }

    public void insertInto(String tableName, List<String> values) throws Exception {
        Table table = getTable(tableName);
        table.insert(values);
    }

    public void select(String tableName, List<String> attributes, Condition whereCondition) throws Exception {
        Table table = getTable(tableName);
        table.select(attributes, whereCondition);
    }

    public void deleteFrom(String tableName, Condition whereCondition) throws Exception {
        Table table = getTable(tableName);
        int deletedCount = table.delete(whereCondition);
        System.out.println(deletedCount + " record(s) deleted");

        // If no WHERE clause and all records deleted, remove the table
        if (whereCondition == null) {
            tables.remove(tableName.toLowerCase());
            System.out.println("Table " + tableName + " removed from database");
        }
    }

    public void update(String tableName, Map<String, String> setClauses, Condition whereCondition) throws Exception {
        Table table = getTable(tableName);
        int updatedCount = table.update(setClauses, whereCondition);
        System.out.println(updatedCount + " record(s) updated");
    }

    public void renameTable(String tableName, List<String> newAttrNames) throws Exception {
        Table table = getTable(tableName);
        table.renameAttributes(newAttrNames);
        System.out.println("Table " + tableName + " attributes renamed");
    }

    public void createTableFromSelect(String newTableName, String keyAttr, LetSelectResult result) throws Exception {
        if (tables.containsKey(newTableName.toLowerCase())) {
            throw new Exception("Table " + newTableName + " already exists");
        }

        // Verify key attribute is in selected attributes
        boolean keyFound = false;
        for (String attrName : result.attributeNames) {
            if (attrName.equalsIgnoreCase(keyAttr)) {
                keyFound = true;
                break;
            }
        }

        if (!keyFound) {
            throw new Exception("Key attribute " + keyAttr + " not found in selected attributes");
        }

        // Build CREATE TABLE tokens
        List<String> createTokens = new ArrayList<>();
        for (String attrName : result.attributeNames) {
            createTokens.add(attrName);
            DataType type = result.attributeTypes.get(attrName);
            createTokens.add(type.toString());

            if (attrName.equalsIgnoreCase(keyAttr)) {
                createTokens.add("PRIMARY");
                createTokens.add("KEY");
            }

            createTokens.add(",");
        }
        createTokens.remove(createTokens.size() - 1); // Remove last comma

        // Create the new table
        Table newTable = new Table(newTableName, createTokens);

        // Insert all records from SELECT result
        for (Record record : result.records) {
            List<String> valueTokens = new ArrayList<>();
            for (String attrName : result.attributeNames) {
                Object value = record.getValue(attrName);
                if (value instanceof String) {
                    valueTokens.add("\"" + value + "\"");
                } else {
                    valueTokens.add(value.toString());
                }
            }
            newTable.insert(valueTokens);
        }

        tables.put(newTableName.toLowerCase(), newTable);
        System.out.println("Table " + newTableName + " created from SELECT with key " + keyAttr);
    }

    public void describeAll() {
        if (tables.isEmpty()) {
            System.out.println("No tables in database");
            return;
        }

        for (Table table : tables.values()) {
            table.describe();
            System.out.println();
        }
    }

    public void describeTable(String tableName) throws Exception {
        Table table = getTable(tableName);
        table.describe();
    }

    public static Database load(String dbName) {
        return null;
    }

    public void close() throws Exception {
        for (Table table : tables.values()) {
            table.close();
        }
    }

    public String getName() {
        return name;
    }
}

// ==================== MAIN MINIDBMS CLASS ====================
public class MiniDBMS2 {
    private static Scanner scanner = new Scanner(System.in);
    private static String currentDatabase = null;
    private static Map<String, Database> databases = new HashMap<>();

    public static void main(String[] args) {
        System.out.println("=====================================");
        System.out.println("     MiniDBMS v3.0 - Phase 3");
        System.out.println("=====================================");
        System.out.println("Supported commands:");
        System.out.println("  CREATE DATABASE dbname;");
        System.out.println("  USE dbname;");
        System.out.println("  CREATE TABLE tablename (attr domain [PRIMARY KEY], ...);");
        System.out.println("  INSERT INTO tablename VALUES (val1, val2, ...);");
        System.out.println("  SELECT attr1, attr2, ... FROM tablename [WHERE condition];");
        System.out.println("  SELECT count(*)|min(attr)|max(attr)|avg(attr) FROM tablename [WHERE condition];");
        System.out.println("  UPDATE tablename SET attr = value [, attr = value]* [WHERE condition];");
        System.out.println("  DELETE tablename [WHERE condition];");
        System.out.println("  RENAME tablename (attr1, attr2, ...);");
        System.out.println("  LET tablename KEY attrname SELECT ...;");
        System.out.println("  INPUT filename [OUTPUT filename];");
        System.out.println("  DESCRIBE tablename;");
        System.out.println("  DESCRIBE ALL;");
        System.out.println("  EXIT;");
        System.out.println("=====================================");
        System.out.println();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                for (Database db : databases.values()) {
                    db.close();
                }
            } catch (Exception e) {
                System.err.println("Error during shutdown: " + e.getMessage());
            }
        }));

        while (true) {
            System.out.print("> ");
            String input = readMultilineInput();

            if (input == null || input.trim().isEmpty()) {
                continue;
            }

            try {
                processCommand(input);
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private static String readMultilineInput() {
        StringBuilder sb = new StringBuilder();
        String line;
        boolean inMultiLine = false;

        while (true) {
            if (!inMultiLine) {
                if (!scanner.hasNextLine()) {
                    return null;
                }
                line = scanner.nextLine();
            } else {
                System.out.print("... ");
                if (!scanner.hasNextLine()) {
                    return null;
                }
                line = scanner.nextLine();
            }

            if (sb.length() == 0) {
                sb.append(line);
            } else {
                sb.append(" ").append(line);
            }

            if (line.trim().endsWith(";")) {
                break;
            }
            inMultiLine = true;
        }

        return sb.toString();
    }

    private static void processCommand(String input) throws Exception {
        input = input.substring(0, input.lastIndexOf(';')).trim();
        List<String> tokens = tokenize(input);

        if (tokens.isEmpty()) {
            return;
        }

        String command = tokens.get(0).toUpperCase();

        switch (command) {
            case "CREATE":
                parseCreate(tokens);
                break;
            case "USE":
                parseUse(tokens);
                break;
            case "DESCRIBE":
                parseDescribe(tokens);
                break;
            case "INSERT":
                parseInsert(tokens);
                break;
            case "SELECT":
                parseSelect(tokens);
                break;
            case "UPDATE":
                parseUpdate(tokens);
                break;
            case "DELETE":
                parseDelete(tokens);
                break;
            case "RENAME":
                parseRename(tokens);
                break;
            case "LET":
                parseLet(tokens);
                break;
            case "INPUT":
                parseInput(tokens);
                break;
            case "EXIT":
                System.out.println("Goodbye!");
                for (Database db : databases.values()) {
                    db.close();
                }
                System.exit(0);
                break;
            default:
                System.out.println("Unknown command: " + command);
        }
    }

    private static List<String> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '"') {
                inQuotes = !inQuotes;
                current.append(c);
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current = new StringBuilder();
                }
            } else if ((c == '(' || c == ')' || c == ',' || c == '=' || c == '!' || c == '<' || c == '>') && !inQuotes) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current = new StringBuilder();
                }

                if ((c == '!' || c == '<' || c == '>') && i + 1 < input.length() && input.charAt(i + 1) == '=') {
                    tokens.add(String.valueOf(c) + "=");
                    i++;
                } else {
                    tokens.add(String.valueOf(c));
                }
            } else {
                current.append(c);
            }
        }

        if (current.length() > 0) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    private static void parseCreate(List<String> tokens) throws Exception {
        if (tokens.size() < 2) {
            throw new Exception("Invalid CREATE command");
        }

        String type = tokens.get(1).toUpperCase();

        if (type.equals("DATABASE")) {
            if (tokens.size() < 3) {
                throw new Exception("CREATE DATABASE requires a name");
            }
            String dbName = tokens.get(2);
            createDatabase(dbName);
        } else if (type.equals("TABLE")) {
            if (currentDatabase == null) {
                throw new Exception("No database selected");
            }
            parseCreateTable(tokens);
        } else {
            throw new Exception("Unknown CREATE type: " + type);
        }
    }

    private static void parseCreateTable(List<String> tokens) throws Exception {
        if (tokens.size() < 4 || !tokens.get(3).equals("(")) {
            throw new Exception("Invalid CREATE TABLE syntax");
        }

        String tableName = tokens.get(2);

        List<String> attrTokens = new ArrayList<>();
        int i = 4;
        while (i < tokens.size() && !tokens.get(i).equals(")")) {
            attrTokens.add(tokens.get(i));
            i++;
        }

        if (i >= tokens.size()) {
            throw new Exception("Missing closing parenthesis in CREATE TABLE");
        }

        Database db = databases.get(currentDatabase);
        if (db == null) {
            db = new Database(currentDatabase);
            databases.put(currentDatabase, db);
        }

        db.createTable(tableName, attrTokens);
    }

    private static void parseInsert(List<String> tokens) throws Exception {
        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        if (tokens.size() < 3 || !tokens.get(1).toUpperCase().equals("INTO")) {
            throw new Exception("Invalid INSERT syntax. Use: INSERT INTO tablename VALUES (...);");
        }

        String tableName = tokens.get(2);

        int valuesIndex = -1;
        for (int i = 3; i < tokens.size(); i++) {
            if (tokens.get(i).toUpperCase().equals("VALUES")) {
                valuesIndex = i;
                break;
            }
        }

        if (valuesIndex == -1 || valuesIndex + 1 >= tokens.size() || !tokens.get(valuesIndex + 1).equals("(")) {
            throw new Exception("Invalid INSERT syntax. Missing VALUES clause.");
        }

        List<String> valueTokens = new ArrayList<>();
        int i = valuesIndex + 2;

        while (i < tokens.size()) {
            String token = tokens.get(i);

            if (token.equals(")")) {
                break;
            }

            if (token.equals(",")) {
                i++;
                continue;
            }

            valueTokens.add(token);
            i++;
        }

        Database db = databases.get(currentDatabase);
        db.insertInto(tableName, valueTokens);
    }

    private static void parseSelect(List<String> tokens) throws Exception {
        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        // Check for aggregate functions
        if (tokens.size() > 1) {
            String firstToken = tokens.get(1).toUpperCase();
            if (firstToken.equals("COUNT") || firstToken.equals("MIN") ||
                    firstToken.equals("MAX") || firstToken.equals("AVG")) {
                parseAggregateSelect(tokens);
                return;
            }
        }

        // Regular SELECT parsing
        List<String> attrList = new ArrayList<>();
        int i = 1;

        if (i < tokens.size() && tokens.get(i).equals("*")) {
            attrList.add("*");
            i++;
        } else {
            while (i < tokens.size() && !tokens.get(i).toUpperCase().equals("FROM")) {
                if (!tokens.get(i).equals(",")) {
                    attrList.add(tokens.get(i));
                }
                i++;
            }
        }

        if (i >= tokens.size() || !tokens.get(i).toUpperCase().equals("FROM")) {
            throw new Exception("Invalid SELECT syntax. Missing FROM clause.");
        }

        i++;

        if (i >= tokens.size()) {
            throw new Exception("Invalid SELECT syntax. Missing table name.");
        }
        String tableName = tokens.get(i);
        i++;

        Condition whereCondition = null;
        if (i < tokens.size() && tokens.get(i).toUpperCase().equals("WHERE")) {
            i++;
            if (i + 2 >= tokens.size()) {
                throw new Exception("Invalid WHERE clause");
            }

            String leftAttr = tokens.get(i);
            String operator = tokens.get(i + 1);
            String right = tokens.get(i + 2);

            boolean isConstant = determineIfConstant(right);
            whereCondition = new Condition(leftAttr, operator, right, isConstant);
        }

        Database db = databases.get(currentDatabase);
        db.select(tableName, attrList, whereCondition);
    }

    private static void parseAggregateSelect(List<String> tokens) throws Exception {
        String function = tokens.get(1).toUpperCase();
        String attribute;
        int i = 2;

        // Handle count(*) specially
        if (function.equals("COUNT") && tokens.get(2).equals("(*)")) {
            attribute = "*";
            i = 3;
        } else {
            // Parse attribute name (might be in parentheses)
            if (tokens.get(2).startsWith("(")) {
                attribute = tokens.get(2).substring(1);
                if (attribute.endsWith(")")) {
                    attribute = attribute.substring(0, attribute.length() - 1);
                }
                i = 3;
            } else {
                attribute = tokens.get(2);
                i = 3;
                // Skip closing parenthesis if present
                if (i < tokens.size() && tokens.get(i).equals(")")) {
                    i++;
                }
            }
        }

        // Find FROM clause
        while (i < tokens.size() && !tokens.get(i).toUpperCase().equals("FROM")) {
            i++;
        }

        if (i >= tokens.size() || !tokens.get(i).toUpperCase().equals("FROM")) {
            throw new Exception("Invalid SELECT syntax. Missing FROM clause.");
        }

        i++;

        if (i >= tokens.size()) {
            throw new Exception("Invalid SELECT syntax. Missing table name.");
        }

        String tableName = tokens.get(i);
        i++;

        // Parse WHERE clause if present
        Condition whereCondition = null;
        if (i < tokens.size() && tokens.get(i).toUpperCase().equals("WHERE")) {
            i++;
            if (i + 2 >= tokens.size()) {
                throw new Exception("Invalid WHERE clause");
            }

            String leftAttr = tokens.get(i);
            String operator = tokens.get(i + 1);
            String right = tokens.get(i + 2);

            boolean isConstant = determineIfConstant(right);
            whereCondition = new Condition(leftAttr, operator, right, isConstant);
        }

        Database db = databases.get(currentDatabase);
        Table table = db.getTable(tableName);
        table.selectAggregate(function, attribute, whereCondition);
    }

    private static void parseUpdate(List<String> tokens) throws Exception {
        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        if (tokens.size() < 4 || !tokens.get(2).toUpperCase().equals("SET")) {
            throw new Exception("Invalid UPDATE syntax. Use: UPDATE tablename SET attr = constant [, attr = constant]* [WHERE condition];");
        }

        String tableName = tokens.get(1);

        // Parse SET clauses
        Map<String, String> setClauses = new HashMap<>();
        int i = 3;

        while (i < tokens.size() && !tokens.get(i).toUpperCase().equals("WHERE")) {
            String attr = tokens.get(i);
            if (i + 1 >= tokens.size() || !tokens.get(i + 1).equals("=")) {
                throw new Exception("Invalid SET syntax. Expected '=' after attribute");
            }
            i += 2; // Skip =
            if (i >= tokens.size()) {
                throw new Exception("Invalid SET syntax. Missing value");
            }
            String value = tokens.get(i);
            setClauses.put(attr, value);
            i++;

            // Check for comma
            if (i < tokens.size() && tokens.get(i).equals(",")) {
                i++;
            }
        }

        // Parse WHERE clause if present
        Condition whereCondition = null;
        if (i < tokens.size() && tokens.get(i).toUpperCase().equals("WHERE")) {
            i++;
            if (i + 2 >= tokens.size()) {
                throw new Exception("Invalid WHERE clause");
            }

            String leftAttr = tokens.get(i);
            String operator = tokens.get(i + 1);
            String right = tokens.get(i + 2);

            boolean isConstant = determineIfConstant(right);
            whereCondition = new Condition(leftAttr, operator, right, isConstant);
        }

        Database db = databases.get(currentDatabase);
        db.update(tableName, setClauses, whereCondition);
    }

    private static void parseDelete(List<String> tokens) throws Exception {
        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        if (tokens.size() < 2) {
            throw new Exception("Invalid DELETE syntax. Use: DELETE tablename [WHERE condition];");
        }

        String tableName = tokens.get(1);
        int i = 2;

        Condition whereCondition = null;

        // Check for WHERE clause
        if (i < tokens.size() && tokens.get(i).toUpperCase().equals("WHERE")) {
            i++;
            if (i + 2 >= tokens.size()) {
                throw new Exception("Invalid WHERE clause");
            }

            String leftAttr = tokens.get(i);
            String operator = tokens.get(i + 1);
            String right = tokens.get(i + 2);

            boolean isConstant = determineIfConstant(right);
            whereCondition = new Condition(leftAttr, operator, right, isConstant);
        }

        Database db = databases.get(currentDatabase);
        db.deleteFrom(tableName, whereCondition);
    }

    private static void parseRename(List<String> tokens) throws Exception {
        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        if (tokens.size() < 4 || !tokens.get(2).equals("(")) {
            throw new Exception("Invalid RENAME syntax. Use: RENAME tablename (attr1, attr2, ...);");
        }

        String tableName = tokens.get(1);

        // Parse new attribute names
        List<String> newAttrNames = new ArrayList<>();
        int i = 3;
        while (i < tokens.size() && !tokens.get(i).equals(")")) {
            if (!tokens.get(i).equals(",")) {
                newAttrNames.add(tokens.get(i));
            }
            i++;
        }

        Database db = databases.get(currentDatabase);
        db.renameTable(tableName, newAttrNames);
    }

    private static void parseLet(List<String> tokens) throws Exception {
        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        if (tokens.size() < 5 || !tokens.get(2).toUpperCase().equals("KEY")) {
            throw new Exception("Invalid LET syntax. Use: LET tablename KEY attrname <SELECT OPERATION>;");
        }

        String newTableName = tokens.get(1).toLowerCase();
        String keyAttr = tokens.get(3).toLowerCase();

        // Find the SELECT operation (should start after KEY attrname)
        int selectIndex = 4;
        while (selectIndex < tokens.size() && !tokens.get(selectIndex).toUpperCase().equals("SELECT")) {
            selectIndex++;
        }

        if (selectIndex >= tokens.size()) {
            throw new Exception("Missing SELECT operation in LET command");
        }

        // Extract SELECT tokens
        List<String> selectTokens = tokens.subList(selectIndex, tokens.size());

        // Parse and execute the SELECT to get results
        Database db = databases.get(currentDatabase);

        // Parse the SELECT operation
        LetSelectResult result = parseLetSelect(selectTokens, db);

        // Create new table from results
        db.createTableFromSelect(newTableName, keyAttr, result);
    }

    private static LetSelectResult parseLetSelect(List<String> tokens, Database db) throws Exception {
        List<String> attrList = new ArrayList<>();
        int i = 1; // Skip SELECT token

        // Parse attribute list
        if (i < tokens.size() && tokens.get(i).equals("*")) {
            attrList.add("*");
            i++;
        } else {
            while (i < tokens.size() && !tokens.get(i).toUpperCase().equals("FROM")) {
                if (!tokens.get(i).equals(",")) {
                    attrList.add(tokens.get(i));
                }
                i++;
            }
        }

        if (i >= tokens.size() || !tokens.get(i).toUpperCase().equals("FROM")) {
            throw new Exception("Invalid SELECT syntax in LET command");
        }

        i++;

        if (i >= tokens.size()) {
            throw new Exception("Missing table name in LET command");
        }

        String tableName = tokens.get(i);
        i++;

        // Parse WHERE clause if present
        Condition whereCondition = null;
        if (i < tokens.size() && tokens.get(i).toUpperCase().equals("WHERE")) {
            i++;
            if (i + 2 >= tokens.size()) {
                throw new Exception("Invalid WHERE clause in LET command");
            }

            String leftAttr = tokens.get(i);
            String operator = tokens.get(i + 1);
            String right = tokens.get(i + 2);

            boolean isConstant = determineIfConstant(right);
            whereCondition = new Condition(leftAttr, operator, right, isConstant);
        }

        // Execute the SELECT
        Table table = db.getTable(tableName);
        List<Record> results = new ArrayList<>();
        Map<String, DataType> attributeTypes = new HashMap<>();

        // Determine which attributes to select
        List<String> displayAttrs;
        if (attrList.size() == 1 && attrList.get(0).equals("*")) {
            displayAttrs = new ArrayList<>();
            for (Attribute attr : table.getAttributes()) {
                displayAttrs.add(attr.getName());
                attributeTypes.put(attr.getName(), attr.getType());
            }
        } else {
            displayAttrs = attrList;
            for (String attrName : attrList) {
                Attribute attr = table.getAttribute(attrName);
                if (attr == null) {
                    throw new Exception("Unknown attribute: " + attrName);
                }
                attributeTypes.put(attrName, attr.getType());
            }
        }

        // Get records
        List<Long> recordPositions;
        if (whereCondition != null && whereCondition.isKeyCondition(table.getPrimaryKey())) {
            Object keyValue = whereCondition.getConstantValue();
            Attribute keyAttr = table.getAttribute(table.getPrimaryKey());
            Object parsedKey = keyAttr.parseValue(keyValue.toString());
            Long position = table.getIndex().search((Comparable) parsedKey);
            recordPositions = position != null ? Collections.singletonList(position) : new ArrayList<>();
        } else if (table.getPrimaryKey() != null && table.getIndex() != null) {
            recordPositions = table.getIndex().inOrderTraversal();
        } else {
            recordPositions = table.getAllRecordPositions();
        }

        for (Long pos : recordPositions) {
            Record record = table.readRecordAtPosition(pos);
            if (record != null) {
                if (whereCondition == null || whereCondition.evaluate(record, table.getAttributes())) {
                    results.add(record);
                }
            }
        }

        return new LetSelectResult(displayAttrs, results, attributeTypes);
    }

    private static void parseInput(List<String> tokens) throws Exception {
        if (tokens.size() < 2) {
            throw new Exception("Invalid INPUT syntax. Use: INPUT filename [OUTPUT filename];");
        }

        String inputFile = tokens.get(1);
        String outputFile = null;

        // Check for OUTPUT clause
        if (tokens.size() > 2 && tokens.get(2).toUpperCase().equals("OUTPUT")) {
            if (tokens.size() < 4) {
                throw new Exception("Missing output filename");
            }
            outputFile = tokens.get(3);
        }

        processInputFile(inputFile, outputFile);
    }

    private static void processInputFile(String inputFile, String outputFile) throws Exception {
        File file = new File(inputFile);
        if (!file.exists()) {
            throw new Exception("Input file not found: " + inputFile);
        }

        // Save current output stream if redirecting
        PrintStream originalOut = System.out;
        PrintStream fileOut = null;

        try {
            if (outputFile != null) {
                fileOut = new PrintStream(new FileOutputStream(outputFile));
                System.setOut(fileOut);
            }

            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                StringBuilder command = new StringBuilder();
                String line;

                System.out.println("Processing input file: " + inputFile);
                System.out.println("=====================================");

                while ((line = reader.readLine()) != null) {
                    // Skip empty lines and comments
                    if (line.trim().isEmpty() || line.trim().startsWith("--")) {
                        continue;
                    }

                    command.append(line).append(" ");

                    if (line.trim().endsWith(";")) {
                        // Execute the command
                        String cmd = command.toString().trim();
                        System.out.println("\n> " + cmd);

                        try {
                            processCommand(cmd);
                        } catch (Exception e) {
                            System.out.println("Error: " + e.getMessage());
                        }

                        command = new StringBuilder();
                    }
                }

                System.out.println("\n=====================================");
                System.out.println("Input file processing complete");
            }
        } finally {
            if (fileOut != null) {
                System.setOut(originalOut);
                fileOut.close();
            }
        }
    }

    private static boolean determineIfConstant(String token) {
        if (token.startsWith("\"") && token.endsWith("\"")) {
            return true;
        }
        if (token.matches("-?\\d+(\\.\\d+)?")) {
            return true;
        }
        if (token.toUpperCase().equals("TRUE") || token.toUpperCase().equals("FALSE")) {
            return true;
        }
        if (token.length() > 0 && (Character.isLetter(token.charAt(0)) || token.charAt(0) == '_')) {
            return false;
        }
        return true;
    }

    private static void parseUse(List<String> tokens) throws Exception {
        if (tokens.size() < 2) {
            throw new Exception("USE requires a database name");
        }

        String dbName = tokens.get(1);
        useDatabase(dbName);
    }

    private static void parseDescribe(List<String> tokens) throws Exception {
        if (tokens.size() < 2) {
            throw new Exception("DESCRIBE requires ALL or a table name");
        }

        if (currentDatabase == null) {
            throw new Exception("No database selected");
        }

        String target = tokens.get(1);
        Database db = databases.get(currentDatabase);

        if (target.toUpperCase().equals("ALL")) {
            db.describeAll();
        } else {
            db.describeTable(target);
        }
    }

    private static void createDatabase(String dbName) throws Exception {
        if (databases.containsKey(dbName)) {
            throw new Exception("Database " + dbName + " already exists");
        }

        Database db = new Database(dbName);
        databases.put(dbName, db);
        System.out.println("Database " + dbName + " created");
    }

    private static void useDatabase(String dbName) throws Exception {
        if (!databases.containsKey(dbName)) {
            Database db = Database.load(dbName);
            if (db == null) {
                throw new Exception("Database " + dbName + " does not exist");
            }
            databases.put(dbName, db);
        }

        if (currentDatabase != null) {
            databases.get(currentDatabase).close();
        }

        currentDatabase = dbName;
        System.out.println("Using database " + dbName);
    }
}
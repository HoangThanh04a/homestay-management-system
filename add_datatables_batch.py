#!/usr/bin/env python3
"""
Script to add datatable class and jQuery/DataTables JS to all list.html files
"""

import os
import re

# List of files to update
files = [
    r"c:\Users\Windows\Downloads\demo\demo\src\main\resources\templates\host\rooms\list.html",
    r"c:\Users\Windows\Downloads\demo\demo\src\main\resources\templates\host\room-types\list.html",
    r"c:\Users\Windows\Downloads\demo\demo\src\main\resources\templates\host\reviews\list.html",
    r"c:\Users\Windows\Downloads\demo\demo\src\main\resources\templates\host\messages\list.html",
    r"c:\Users\Windows\Downloads\demo\demo\src\main\resources\templates\admin\messages\list.html",
]

def add_datatable_class(content):
    """Add datatable class to table tag"""
    # Find <table class="table... but not already having datatable
    pattern = r'(<table\s+class="table[^"]*)"(?!\s*datatable)'
    replacement = r'\1 datatable"'
    return re.sub(pattern, replacement, content)

def add_scripts(content):
    """Add jQuery and DataTables JS before Bootstrap JS"""
    # Find the Bootstrap JS script tag
    bootstrap_pattern = r'(\s*<script\s+src="https://cdn\.jsdelivr\.net/npm/bootstrap@5\.3\.0/dist/js/bootstrap\.bundle\.min\.js"[^>]*></script>)'
    
    scripts_to_add = '''    <!-- jQuery (required for DataTables) -->
    <script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>
    
    <!-- DataTables JS -->
    <div th:replace="~{fragments/datatables :: datatables-js}"></div>
    
'''
    
    # Check if scripts already added
    if 'jquery-3.7.1.min.js' in content:
        return content
    
    replacement = scripts_to_add + r'\1'
    return re.sub(bootstrap_pattern, replacement, content)

def process_file(filepath):
    """Process a single file"""
    try:
        with open(filepath, 'r', encoding='utf-8') as f:
            content = f.read()
        
        # Add datatable class
        content = add_datatable_class(content)
        
        # Add scripts
        content = add_scripts(content)
        
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(content)
        
        print(f"✓ Processed: {os.path.basename(filepath)}")
        return True
    except Exception as e:
        print(f"✗ Error processing {filepath}: {e}")
        return False

def main():
    print("=" * 60)
    print("Adding DataTables to remaining list pages...")
    print("=" * 60)
    print()
    
    success_count = 0
    for filepath in files:
        if os.path.exists(filepath):
            if process_file(filepath):
                success_count += 1
        else:
            print(f"✗ File not found: {filepath}")
    
    print()
    print("=" * 60)
    print(f"Completed: {success_count}/{len(files)} files processed successfully")
    print("=" * 60)

if __name__ == "__main__":
    main()

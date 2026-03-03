import sys
try:
    with open('build_after_cleanup.txt', 'r', encoding='utf-16') as f:
        print(f.read())
except:
    try:
        with open('build_after_cleanup.txt', 'r', encoding='utf-8') as f:
            print(f.read())
    except Exception as e:
        print(f"Error: {e}")

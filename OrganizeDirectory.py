#!/usr/bin/env python3
"""
目录树生成器 - 忽略 */build/* 和 */.git/* 目录
"""

import os
import sys
from pathlib import Path

def should_ignore(path):
    """
    判断路径是否应该被忽略
    忽略规则: 
    - 任何路径中包含 /build/ 的目录及其所有子内容
    - 任何路径中包含 /.git/ 的目录及其所有子内容
    """
    path_str = str(path).replace('\\', '/')  # Windows路径兼容
    
    # 检查路径中是否包含 /build/ 或 /.git/ 段
    parts = path_str.split('/')
    for i, part in enumerate(parts):
        if i > 0:  # 确保不是根目录
            if part == 'build' or part == '.git':
                return True
    return False

def generate_tree(directory, prefix="", is_last=True):
    """
    递归生成目录树
    
    Args:
        directory: 当前目录路径
        prefix: 行前缀
        is_last: 当前项是否为父目录的最后一项
    """
    lines = []
    
    try:
        # 获取目录内容
        items = list(directory.iterdir())
        
        # 分离目录和文件，目录优先
        dirs = []
        files = []
        
        for item in items:
            # 检查是否应该忽略
            if should_ignore(item):
                continue
                
            if item.is_dir():
                dirs.append(item)
            else:
                files.append(item)
        
        # 排序（不区分大小写）
        dirs.sort(key=lambda x: x.name.lower())
        files.sort(key=lambda x: x.name.lower())
        
        # 合并：先目录后文件
        sorted_items = dirs + files
        
        for i, item in enumerate(sorted_items):
            is_last_item = (i == len(sorted_items) - 1)
            
            # 构建当前行的前缀
            if is_last:
                current_prefix = "└── "
                next_prefix = "    "
            else:
                current_prefix = "├── "
                next_prefix = "│   "
            
            # 添加当前项到输出
            lines.append(f"{prefix}{current_prefix}{item.name}")
            
            # 如果是目录，递归处理
            if item.is_dir():
                next_prefix_full = prefix + next_prefix
                lines.extend(generate_tree(
                    item, 
                    next_prefix_full, 
                    is_last_item
                ))
    
    except PermissionError:
        lines.append(f"{prefix}└── [权限被拒绝]")
    except Exception as e:
        lines.append(f"{prefix}└── [错误: {e}]")
    
    return lines

def count_items(tree_lines):
    """统计树中的项目数量（排除树形符号和标题行）"""
    count = 0
    for line in tree_lines:
        # 只统计包含文件/目录名的行（不包含纯符号或错误信息）
        if line and not line.strip().startswith('[') and not line.startswith('   '):
            count += 1
    return count

def main():
    """主函数"""
    # 获取当前目录
    current_dir = Path.cwd()
    
    print(f"📁 {current_dir.name}/")
    print("   (忽略所有包含 /build/ 或 /.git/ 的目录)")
    print("-" * 50)
    
    # 生成树
    tree_lines = generate_tree(current_dir, "", True)
    
    # 输出结果
    for line in tree_lines:
        print(line)
    
    print("-" * 50)
    print(f"总共 {len(tree_lines)} 个项目")

if __name__ == "__main__":
    main()
# Copyright 2015 Google Inc. All Rights Reserved.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
from .byteio import Reader
from .dalvik import parseBytecode
from .util import signExtend

NO_INDEX = 0xFFFFFFFF

def typeList(dex, off, parseClsDesc=False):
    if off == 0:
        return []
    st = dex.stream(off)
    size = st.u32()
    idxs = [st.u16() for _ in range(size)]
    func = dex.clsType if parseClsDesc else dex.type
    return list(map(func, idxs))

def encodedValue(dex, stream):
    tag = stream.u8()
    vtype, varg = tag & 31, tag >> 5

    if vtype == 0x1c: # ARRAY
        size = stream.uleb128()
        return [encodedValue(dex, stream) for _ in range(size)]
    if vtype == 0x1d: # ANNOTATION
        # We don't actually care about annotations but still need to read it to
        # find out how much data is taken up
        stream.uleb128()
        for _ in range(stream.uleb128()):
            stream.uleb128()
            encodedValue(dex, stream)
        return None
    if vtype == 0x1e: # NULL
        return None

    # For the rest, we just return it as unsigned integers without recording type
    # extended to either u32 or u64 depending on int/float or long/double
    if vtype == 0x1f: # BOOLEAN
        return b'I', varg
    # the rest are an int encoded into varg + 1 bytes in some way
    size = varg + 1
    val = sum(stream.u8() << (i*8) for i in range(size))

    if vtype == 0x00: # BYTE
        return b'I', signExtend(val, 8) % (1<<32)
    if vtype == 0x02: # SHORT
        return b'I', signExtend(val, 16) % (1<<32)
    if vtype == 0x03: # CHAR
        return b'I', val
    if vtype == 0x04: # INT
        return b'I', val

    if vtype == 0x06: # LONG
        return b'J', val

    # floats are 0 extended to the right
    if vtype == 0x10: # FLOAT
        return b'F', val << (32 - size * 8)
    if vtype == 0x11: # DOUBLE
        return b'D', val << (64 - size * 8)

    if vtype == 0x17: # STRING
        return b'Ljava/lang/String;', dex.string(val)
    if vtype == 0x18: # TYPE
        return b'Ljava/lang/Class;', dex.clsType(val)

class MFIdMixin:
    def triple(self): return self.cname, self.name, self.desc

class FieldId(MFIdMixin):
    def __init__(self, dex, field_idx):
        stream = dex.stream(dex.field_ids.off + field_idx * 8)
        self.cname = dex.clsType(stream.u16())
        self.desc = dex.type(stream.u16())
        self.name = dex.string(stream.u32())

class Field:
    def __init__(self, dex, field_idx, access):
        self.field_idx = field_idx
        self.id = FieldId(dex, field_idx)
        self.access = access
        self.constant_value = None # will be set later
        self.signature = None
        self.runtime_annotations = []

class MethodId(MFIdMixin):
    def __init__(self, dex, method_idx):
        stream = dex.stream(dex.method_ids.off + method_idx * 8)
        self.cname = dex.clsType(stream.u16())
        proto_idx = stream.u16()
        self.name = dex.string(stream.u32())

        stream2 = dex.stream(dex.proto_ids.off + proto_idx * 12)
        shorty_idx, return_idx, parameters_off = stream2.u32(), stream2.u32(), stream2.u32()
        self.return_type = dex.type(return_idx)
        self.param_types = typeList(dex, parameters_off)

        # rearrange things to Java format
        parts = [b'('] + self.param_types + [b')', self.return_type]
        self.desc = b''.join(parts)

    def getSpacedParamTypes(self, isstatic):
        results = []
        if not isstatic:
            if self.cname.startswith(b'['):
                results.append(self.cname)
            else:
                results.append(b'L' + self.cname + b';')

        for ptype in self.param_types:
            results.append(ptype)
            if ptype == b'J' or ptype == b'D':
                results.append(None)
        return results

class TryItem:
    def __init__(self, stream):
        self.start, self.count, self.handler_off = stream.u32(), stream.u16(), stream.u16()
        self.end = self.start + self.count
        self.catches = None # to be filled in later

    def finish(self, dex, list_off):
        stream = dex.stream(list_off + self.handler_off)
        size = stream.sleb128()
        self.catches = results = []
        for _ in range(abs(size)):
            results.append((dex.clsType(stream.uleb128()), stream.uleb128()))
        if size <= 0:
            results.append((b'java/lang/Throwable', stream.uleb128()))

class CodeItem:
    def __init__(self, dex, offset):
        stream = dex.stream(offset)
        self.nregs = registers_size = stream.u16()
        ins_size = stream.u16()
        outs_size = stream.u16()
        tries_size = stream.u16()
        debug_off = stream.u32()
        self.insns_size = stream.u32()
        insns_start_pos = stream.pos
        insns = [stream.u16() for _ in range(self.insns_size)]
        if tries_size and self.insns_size & 1:
            stream.u16() # padding
        self.tries = [TryItem(stream) for _ in range(tries_size)]
        self.list_off = stream.pos
        for item in self.tries:
            item.finish(dex, self.list_off)

        catch_addrs = set()
        for tryi in self.tries:
            catch_addrs.update(t[1] for t in tryi.catches)
        self.bytecode = parseBytecode(dex, insns_start_pos, insns, catch_addrs)

class Method:
    def __init__(self, dex, method_idx, access, code_off):
        self.dex = dex
        self.method_idx = method_idx
        self.id = MethodId(dex, method_idx)
        self.access = access
        self.code_off = code_off
        self.code = CodeItem(dex, code_off) if code_off else None
        self.signature = None
        self.runtime_annotations = []
        self.annotation_default = None

class ClassData:
    def __init__(self, dex, offset):
        self.fields = []
        self.methods = []
        # for offset 0, leave dummy data with no fields or methods
        if offset != 0:
            self._parse(dex, dex.stream(offset))

    def _parse(self, dex, stream):
        numstatic = stream.uleb128()
        numinstance = stream.uleb128()
        numdirect = stream.uleb128()
        numvirtual = stream.uleb128()

        fields = self.fields
        for num in (numstatic, numinstance):
            field_idx = 0
            for i in range(num):
                field_idx += stream.uleb128()
                fields.append(Field(dex, field_idx, stream.uleb128()))

        methods = self.methods
        for num in (numdirect, numvirtual):
            method_idx = 0
            for i in range(num):
                method_idx += stream.uleb128()
                methods.append(Method(dex, method_idx, stream.uleb128(), stream.uleb128()))

def _encodedAnnotationValue(dex, stream):
    tag = stream.u8()
    vtype, varg = tag & 31, tag >> 5
    if vtype == 0x1c: # ARRAY
        size = stream.uleb128()
        return ('[', [_encodedAnnotationValue(dex, stream) for _ in range(size)])
    if vtype == 0x1d: # ANNOTATION
        ann_type = dex.type(stream.uleb128())
        pairs = []
        for _ in range(stream.uleb128()):
            name = dex.string(stream.uleb128())
            val = _encodedAnnotationValue(dex, stream)
            if val is not None:
                pairs.append((name, val))
        return ('@', (ann_type, pairs))
    if vtype == 0x1e: # NULL
        return None
    if vtype == 0x1f: # BOOLEAN
        return ('Z', varg)
    size = varg + 1
    val = sum(stream.u8() << (i*8) for i in range(size))
    if vtype == 0x00:
        return ('B', signExtend(val, 8) % (1<<32))
    if vtype == 0x02:
        return ('S', signExtend(val, 16) % (1<<32))
    if vtype == 0x03:
        return ('C', val)
    if vtype == 0x04:
        return ('I', val)
    if vtype == 0x06:
        return ('J', val)
    if vtype == 0x10:
        return ('F', val << (32 - size * 8))
    if vtype == 0x11:
        return ('D', val << (64 - size * 8))
    if vtype == 0x17:
        return ('s', dex.string(val))
    if vtype == 0x18:
        return ('c', dex.type(val))
    if vtype == 0x1b:
        fid = dex.field_id(val)
        return ('e', (fid.desc, fid.name))
    return None

def _parseAnnotationsFromSet(dex, set_off):
    if not set_off:
        return None, [], {}
    st = dex.stream(set_off)
    ann_offs = [st.u32() for _ in range(st.u32())]
    sig = None
    runtime_anns = []
    ann_defaults = {}
    for ann_off in ann_offs:
        st2 = dex.stream(ann_off)
        vis = st2.u8()
        ann_type = dex.type(st2.uleb128())
        elem_count = st2.uleb128()
        if ann_type == b'Ldalvik/annotation/Signature;':
            for _ in range(elem_count):
                name = dex.string(st2.uleb128())
                val = _encodedAnnotationValue(dex, st2)
                if name == b'value' and val and val[0] == '[':
                    parts = [item[1] for item in val[1] if item and item[0] == 's' and isinstance(item[1], bytes)]
                    if parts:
                        sig = b''.join(parts)
        elif ann_type == b'Ldalvik/annotation/AnnotationDefault;':
            for _ in range(elem_count):
                name = dex.string(st2.uleb128())
                val = _encodedAnnotationValue(dex, st2)
                if name == b'value' and val and val[0] == '@':
                    for def_name, def_val in val[1][1]:
                        ann_defaults[def_name] = def_val
        elif vis == 1 and not ann_type.startswith(b'Ldalvik/'):
            pairs = []
            valid = True
            for _ in range(elem_count):
                name = dex.string(st2.uleb128())
                val = _encodedAnnotationValue(dex, st2)
                if val is None:
                    valid = False
                else:
                    pairs.append((name, val))
            if valid:
                runtime_anns.append((ann_type, pairs))
    return sig, runtime_anns, ann_defaults

class DexClass:
    def __init__(self, dex, base_off, i):
        self.dex = dex
        st = dex.stream(base_off + i*32)

        self.name = dex.clsType(st.u32())
        self.access = st.u32()
        super_ = st.u32()
        self.super = dex.clsType(super_) if super_ != NO_INDEX else None
        self.interfaces = typeList(dex, st.u32(), parseClsDesc=True)
        _ = st.u32()
        self.annotations_off = st.u32()
        self.data_off = st.u32()
        self.data = None # parse data lazily in parseData()
        self.constant_values_off = st.u32()
        self.signature = None
        self.runtime_annotations = []

    def parseData(self):
        if self.data is None:
            self.data = ClassData(self.dex, self.data_off)
            if self.constant_values_off:
                stream = self.dex.stream(self.constant_values_off)
                for field in self.data.fields[:stream.uleb128()]:
                    field.constant_value = encodedValue(self.dex, stream)
            if self.annotations_off:
                try:
                    st = self.dex.stream(self.annotations_off)
                    cls_ann_off = st.u32()
                    fields_size = st.u32()
                    methods_size = st.u32()
                    _ = st.u32()
                    self.signature, self.runtime_annotations, ann_defaults = _parseAnnotationsFromSet(self.dex, cls_ann_off)
                    if ann_defaults:
                        for method in self.data.methods:
                            if method.id.name in ann_defaults:
                                method.annotation_default = ann_defaults[method.id.name]
                    field_meta = {}
                    for _ in range(fields_size):
                        fidx, foff = st.u32(), st.u32()
                        sig, anns, _ = _parseAnnotationsFromSet(self.dex, foff)
                        if sig is not None or anns:
                            field_meta[fidx] = (sig, anns)
                    method_meta = {}
                    for _ in range(methods_size):
                        midx, moff = st.u32(), st.u32()
                        sig, anns, _ = _parseAnnotationsFromSet(self.dex, moff)
                        if sig is not None or anns:
                            method_meta[midx] = (sig, anns)
                    if field_meta:
                        for field in self.data.fields:
                            meta = field_meta.get(field.field_idx)
                            if meta:
                                field.signature, field.runtime_annotations = meta
                    if method_meta:
                        for method in self.data.methods:
                            meta = method_meta.get(method.method_idx)
                            if meta:
                                method.signature, method.runtime_annotations = meta
                except Exception:
                    pass

class SizeOff:
    def __init__(self, stream):
        self.size = stream.u32()
        self.off = stream.u32()

class DexFile:
    def __init__(self, data):
        self.raw = data
        stream = Reader(data)

        # parse header
        stream.read(36)
        if stream.u32() != 0x70:
            print('Warning, unexpected header size!')
        if stream.u32() != 0x12345678:
            print('Warning, unexpected endianess tag!')

        self.link = SizeOff(stream)
        self.map_off = stream.u32()
        self.string_ids = SizeOff(stream)
        self.type_ids = SizeOff(stream)
        self.proto_ids = SizeOff(stream)
        self.field_ids = SizeOff(stream)
        self.method_ids = SizeOff(stream)
        self.class_defs = SizeOff(stream)
        self.data = SizeOff(stream)

        defs = self.class_defs
        self.classes = []
        for i in range(defs.size):
            self.classes.append(DexClass(self, defs.off, i))

    def stream(self, offset): return Reader(self.raw, offset)

    def string(self, i):
        data_off = self.stream(self.string_ids.off + i*4).u32()
        stream = self.stream(data_off)
        stream.uleb128() # ignore decoded length
        return stream.readCStr()

    def type(self, i):
        if 0 <= i < NO_INDEX:
            str_idx = self.stream(self.type_ids.off + i*4).u32()
            return self.string(str_idx)

    def clsType(self, i):
        # Can be either class _name_ or array _descriptor_
        desc = self.type(i)
        if desc.startswith(b'['):
            return desc
        elif desc.startswith(b'L'):
            return desc[1:-1]
        # Not sure how to handle primative classes properly,
        # but this should hopefully be good enough.
        return desc

    def field_id(self, i): return FieldId(self, i)
    def method_id(self, i): return MethodId(self, i)

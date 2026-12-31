// SPDX-License-Identifier: GPL-2.0-only
#include "hw/pci/pci.h"
#include "hw/pci/pci_device.h"
#include "qemu/module.h"
#include "qapi/error.h"
#include "system/address-spaces.h"

typedef struct {
    PCIDevice pci;
    MemoryRegion ports;
    MemoryRegion shared;
} CardTablet;

static uint32_t card_x, card_y, card_features;

static uint64_t card_read(void *opaque, hwaddr offset, unsigned size)
{
    return 0;
}

static void card_write(void *opaque, hwaddr offset, uint64_t value, unsigned size)
{
    uint32_t req[9] = {0};
    MemTxAttrs ram_only = { .memory = true };
    uint32_t len, type;
    uint64_t now;
    unsigned reply = 4;

    if (offset || size != 4 || value > UINT32_MAX - sizeof(req)) {
        return;
    }
    if (address_space_read(&address_space_memory, value, ram_only,
                           req, sizeof(req)) != MEMTX_OK) {
        return;
    }
    len = le32_to_cpu(req[0]);
    type = le32_to_cpu(req[2]);
    if (len < 24 || le32_to_cpu(req[1]) != 0x10001) {
        return;
    }
    req[3] = 0;
    switch (type) {
    case 1:
        req[6] = cpu_to_le32(card_features | 2);
        req[7] = cpu_to_le32(card_x);
        req[8] = cpu_to_le32(card_y);
        reply = 24;
        break;
    case 2:
        card_features = le32_to_cpu(req[6]) & 5;
        break;
    case 3:
    case 42:
    case 50:
    case 55:
    case 56:
        break;
    case 20:
        req[6] = req[7] = 0;
        reply = 20;
        break;
    case 4:
        req[6] = cpu_to_le32(2);
        req[7] = cpu_to_le32(1);
        req[8] = cpu_to_le32(4);
        reply = 24;
        break;
    case 10:
        now = g_get_real_time() / 1000;
        stq_le_p(&req[6], now);
        reply = 20;
        break;
    case 41:
        req[6] = 0;
        reply = 16;
        break;
    default:
        req[3] = cpu_to_le32(-37);
    }
    if (len < reply + 12) {
        return;
    }
    address_space_write(&address_space_memory, value + 12, ram_only,
                        &req[3], reply);
}

static const MemoryRegionOps card_ports = {
    .read = card_read,
    .write = card_write,
    .endianness = DEVICE_LITTLE_ENDIAN,
};

static void card_realize(PCIDevice *pdev, Error **errp)
{
    CardTablet *s = (CardTablet *)pdev;
    uint32_t *ram;

    pci_config_set_interrupt_pin(pdev->config, 1);
    /* The SDK's vboxadd PCI alias matches only an all-zero subsystem. */
    pci_set_word(pdev->config + PCI_SUBSYSTEM_VENDOR_ID, 0);
    pci_set_word(pdev->config + PCI_SUBSYSTEM_ID, 0);
    memory_region_init_io(&s->ports, OBJECT(pdev), &card_ports, s, "card-ports", 32);
    pci_register_bar(pdev, 0, PCI_BASE_ADDRESS_SPACE_IO, &s->ports);
    if (!memory_region_init_ram(&s->shared, OBJECT(pdev), "card-memory",
                                4 * 1024 * 1024, errp)) {
        return;
    }
    ram = memory_region_get_ram_ptr(&s->shared);
    ram[0] = cpu_to_le32(4 * 1024 * 1024);
    ram[1] = cpu_to_le32(1);
    pci_register_bar(pdev, 1, PCI_BASE_ADDRESS_SPACE_MEMORY, &s->shared);
}

static void card_class(ObjectClass *class, const void *data)
{
    PCIDeviceClass *k = PCI_DEVICE_CLASS(class);
    k->realize = card_realize;
    k->vendor_id = 0x80ee;
    k->device_id = 0xcafe;
    k->class_id = 0x0880;
}

static const TypeInfo card_types[] = {{
    .name = "card-tablet",
    .parent = TYPE_PCI_DEVICE,
    .instance_size = sizeof(CardTablet),
    .class_init = card_class,
    .interfaces = (const InterfaceInfo[]) {
        { INTERFACE_CONVENTIONAL_PCI_DEVICE },
        { },
    },
}};
DEFINE_TYPES(card_types)
